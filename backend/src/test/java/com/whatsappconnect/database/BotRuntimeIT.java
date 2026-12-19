package com.whatsappconnect.database;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import tools.jackson.databind.JsonNode;
import com.whatsappconnect.flows.runtime.BotWorker;
import static com.whatsappconnect.database.ChannelApiIT.*;
import static org.assertj.core.api.Assertions.*;

/** Synthetic signed events + fake sends, real HTTP/transactions/RLS. */
class BotRuntimeIT {
    static Browser member;static String callback;static BotWorker worker;
    @BeforeAll static void boot() throws Exception {
        ChannelApiIT.start();member=browser();var saved=MetaWorkspaceIT.save(member,"123",-1);assertThat(saved.statusCode()).isEqualTo(200);
        callback="/api/integrations/meta/webhook/"+json.readTree(saved.body()).path("integrationId").asString();worker=app.getBean(BotWorker.class);
    }
    @AfterAll static void close() throws Exception {ChannelApiIT.stop();}
    @BeforeEach void reset(){fake.sent.clear();fake.sendFails=false;}
    static String payload(JsonNode channel,String id,String sender,String body,boolean statusOnly){
        var value=new HashMap<String,Object>();value.put("metadata",Map.of("phone_number_id",channel.path("phoneNumberId").asString()));
        if(statusOnly)value.put("statuses",List.of(Map.of("id",id,"status","delivered")));
        else value.put("messages",List.of(Map.of("id",id,"from",sender,"type","text","timestamp",Long.toString(Instant.now().getEpochSecond()),"text",Map.of("body",body))));
        return json.writeValueAsString(Map.of("object","whatsapp_business_account","entry",List.of(Map.of("id","789","changes",List.of(Map.of("field","messages","value",value))))));
    }
    static void deliver(String body) throws Exception {
        var mac=javax.crypto.Mac.getInstance("HmacSHA256");mac.init(new javax.crypto.spec.SecretKeySpec(MetaWorkspaceIT.SECRET.getBytes(java.nio.charset.StandardCharsets.UTF_8),"HmacSHA256"));
        var request=java.net.http.HttpRequest.newBuilder(java.net.URI.create(base+callback)).header("Content-Type","application/json").header("X-Hub-Signature-256","sha256="+HexFormat.of().formatHex(mac.doFinal(body.getBytes(java.nio.charset.StandardCharsets.UTF_8)))).POST(java.net.http.HttpRequest.BodyPublishers.ofString(body)).build();
        assertThat(member.client().send(request,java.net.http.HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(200);
    }
    static void drain(){for(int i=0;i<30&&worker.processOneReceipt();i++){}for(int i=0;i<30&&worker.sendOne();i++){}}
    static JsonNode active(JsonNode channel,String trigger) throws Exception {
        var bot=ChannelBotsIT.bot(member,channel);String path=ChannelBotsIT.F+"/"+bot.path("id").asString();var graph=new HashMap<>(ChannelBotsIT.graph(channel,0,"Welcome from the right number"));graph.put("triggerType",trigger);
        assertThat(req(member,"PUT",path,graph).statusCode()).isEqualTo(200);assertThat(req(member,"POST",path+"/activate",Map.of("expectedRevision",1)).statusCode()).isEqualTo(200);return bot;
    }
    @Test void resolvesContactVariablesAndSendsMediaWithoutReplaying()throws Exception{
        var channel=create(member);var bot=ChannelBotsIT.bot(member,channel);String path=ChannelBotsIT.F+"/"+bot.path("id").asString();
        assertThat(req(member,"POST",ContactMediaIT.F,ContactMediaIT.field("asset_url","text",List.of())).statusCode()).isEqualTo(201);
        assertThat(req(member,"POST",ContactMediaIT.C,Map.of("phone","923006666666","firstName","Maya","lastName","Ali","email","","country","","values",Map.of("asset_url","https://example.com/photo.png"))).statusCode()).isEqualTo(201);
        var graph=new HashMap<>(ChannelBotsIT.graph(channel,0,"Hi {{contact.first_name}}"));graph.put("nodes",List.of(Map.of("key","start","type","start","text","","nextNodeKey","media","x",0,"y",0),Map.of("key","media","type","send_media","text","","nextNodeKey","end","x",400,"y",0,"media",Map.of("type","image","url","{{custom.asset_url}}","caption","Hello {{contact.full_name}}")),Map.of("key","end","type","end","text","","nextNodeKey","","x",800,"y",0)));
        var saved=req(member,"PUT",path,graph);assertThat(saved.statusCode()).as(saved.body()).isEqualTo(200);assertThat(req(member,"POST",path+"/activate",Map.of("expectedRevision",1)).statusCode()).isEqualTo(200);deliver(payload(channel,"wamid."+UUID.randomUUID(),"923006666666","hello",false));drain();assertThat(fake.sent).containsExactly(channel.path("phoneNumberId").asString()+":923006666666:image:https://example.com/photo.png:Hello Maya Ali");
        deliver(payload(channel,"wamid."+UUID.randomUUID(),"923007777777","hello",false));drain();assertThat(fake.sent).hasSize(1);assertThat(owner.queryForObject("SELECT count(*) FROM public.bot_deliveries WHERE channel_id=? AND status='failed'",Integer.class,UUID.fromString(channel.path("id").asString()))).isEqualTo(1);
    }
    @Test void uploadsGalleryAssetToTheDestinationNumber()throws Exception{
        var channel=create(member);byte[] png=Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aVxQAAAAASUVORK5CYII=");var upload=ContactMediaIT.upload(member,"image","runtime.png",png);assertThat(upload.statusCode()).isEqualTo(201);String asset=json.readTree(upload.body()).path("id").asString();
        var bot=ChannelBotsIT.bot(member,channel);String path=ChannelBotsIT.F+"/"+bot.path("id").asString();var graph=new HashMap<>(ChannelBotsIT.graph(channel,0,""));graph.put("nodes",List.of(Map.of("key","start","type","start","text","","nextNodeKey","media","x",0,"y",0),Map.of("key","media","type","send_media","text","","nextNodeKey","end","x",400,"y",0,"media",Map.of("type","image","assetId",asset,"caption","Uploaded image")),Map.of("key","end","type","end","text","","nextNodeKey","","x",800,"y",0)));
        assertThat(req(member,"PUT",path,graph).statusCode()).isEqualTo(200);assertThat(req(member,"POST",path+"/activate",Map.of("expectedRevision",1)).statusCode()).isEqualTo(200);deliver(payload(channel,"wamid."+UUID.randomUUID(),"923008888888","hello",false));drain();assertThat(fake.sent).containsExactly(channel.path("phoneNumberId").asString()+":923008888888:image:999:Uploaded image");
    }
    @Test void routesOnlyMatchingChannelAndDeduplicatesDifferentWebhookBodies() throws Exception {
        var channel=create(member);var other=create(member);active(channel,"keyword");String id="wamid."+UUID.randomUUID();String body=payload(channel,id,"923001111111","Hello please",false);
        deliver(body);deliver(body+" ");deliver(payload(other,"wamid."+UUID.randomUUID(),"923001111111","hello",false));deliver(payload(channel,"wamid.status","923001111111","",true));drain();
        assertThat(fake.sent).containsExactly(channel.path("phoneNumberId").asString()+":923001111111:Welcome from the right number");
        assertThat(owner.queryForObject("SELECT count(*) FROM public.bot_inbound_messages WHERE channel_id=? AND provider_message_id=?",Integer.class,UUID.fromString(channel.path("id").asString()),id)).isEqualTo(1);
        assertThat(owner.queryForObject("SELECT status FROM public.bot_deliveries WHERE channel_id=?",String.class,UUID.fromString(channel.path("id").asString()))).isEqualTo("sent");
    }
    @Test void pauseAndDisconnectCancelQueuedReplies() throws Exception {
        var channel=create(member);var bot=active(channel,"keyword");deliver(payload(channel,"wamid."+UUID.randomUUID(),"923002222222","hello",false));assertThat(worker.processOneReceipt()).isTrue();
        assertThat(req(member,"POST",ChannelBotsIT.F+"/"+bot.path("id").asString()+"/pause",Map.of("expectedRevision",2)).statusCode()).isEqualTo(200);drain();assertThat(fake.sent).isEmpty();
        assertThat(owner.queryForObject("SELECT status FROM public.bot_deliveries WHERE channel_id=?",String.class,UUID.fromString(channel.path("id").asString()))).isEqualTo("skipped");
        var second=create(member);active(second,"keyword");owner.update("UPDATE public.channels SET enabled=false WHERE id=?",UUID.fromString(second.path("id").asString()));deliver(payload(second,"wamid."+UUID.randomUUID(),"923002222222","hello",false));drain();assertThat(fake.sent).isEmpty();
    }
    @Test void firstMessageRunsOnceAndAmbiguousSendsAreNeverRetried() throws Exception {
        var channel=create(member);active(channel,"first_inbound_message");
        deliver(payload(channel,"wamid."+UUID.randomUUID(),"923003333333","hi",false));drain();deliver(payload(channel,"wamid."+UUID.randomUUID(),"923003333333","again",false));drain();assertThat(fake.sent).hasSize(1);
        var other=create(member);active(other,"keyword");fake.sendFails=true;deliver(payload(other,"wamid."+UUID.randomUUID(),"923004444444","hello",false));drain();fake.sendFails=false;drain();assertThat(fake.sent).hasSize(1);
        assertThat(owner.queryForObject("SELECT status FROM public.bot_deliveries WHERE channel_id=?",String.class,UUID.fromString(other.path("id").asString()))).isEqualTo("uncertain");
    }
    @Test void interruptedClaimBecomesUncertainWithoutSendingAgain() throws Exception {
        var channel=create(member);active(channel,"keyword");deliver(payload(channel,"wamid."+UUID.randomUUID(),"923005555555","hello",false));assertThat(worker.processOneReceipt()).isTrue();
        owner.update("UPDATE public.bot_deliveries SET status='sending',updated_at=now()-interval '3 minutes' WHERE channel_id=?",UUID.fromString(channel.path("id").asString()));
        drain();assertThat(fake.sent).isEmpty();assertThat(owner.queryForObject("SELECT status FROM public.bot_deliveries WHERE channel_id=?",String.class,UUID.fromString(channel.path("id").asString()))).isEqualTo("uncertain");
    }
}

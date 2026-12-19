package com.whatsappconnect.database;
import java.util.*;
import org.junit.jupiter.api.*;
import tools.jackson.databind.JsonNode;
import static com.whatsappconnect.database.ChannelApiIT.*;
import static org.assertj.core.api.Assertions.*;

class LinkButtonIT {
 @BeforeAll static void boot()throws Exception{BotRuntimeIT.boot();}
 @AfterAll static void close()throws Exception{BotRuntimeIT.close();}
 @BeforeEach void reset(){fake.sent.clear();fake.sendFails=false;}
 static Map<String,Object> graph(JsonNode channel,long revision,String body,String label,String url,String footer){var result=new HashMap<>(ChannelBotsIT.graph(channel,revision,body));result.put("nodes",List.of(Map.of("key","start","type","start","text","","nextNodeKey","link","x",0,"y",0),Map.of("key","link","type","send_link_button","text",body,"nextNodeKey","end","x",400,"y",0,"linkButton",Map.of("buttonText",label,"url",url,"footer",footer)),Map.of("key","end","type","end","text","","nextNodeKey","","x",800,"y",0)));return result;}
 @Test void persistsResolvesAndSnapshotsCustomFooterAndDeduplicates()throws Exception{
  var user=BotRuntimeIT.member;var channel=create(user);var bot=ChannelBotsIT.bot(user,channel);String path=ChannelBotsIT.F+"/"+bot.path("id").asString();String key="note_"+UUID.randomUUID().toString().substring(0,8);
  assertThat(req(user,"POST",ContactMediaIT.F,ContactMediaIT.field(key,"text",List.of())).statusCode()).isEqualTo(201);
  var contact=Map.of("phone","923001119999","firstName","Maya","lastName","Ali","email","","country","","values",Map.of(key,"Order 73"));var stored=req(user,"POST",ContactMediaIT.C,contact);assertThat(stored.statusCode()).isEqualTo(201);
  var saved=req(user,"PUT",path,graph(channel,0,"Hello {{contact.first_name}}","Open link","https://example.com/orders/{{contact.phone}}","{{custom."+key+"}}"));assertThat(saved.statusCode()).as(saved.body()).isEqualTo(200);assertThat(json.readTree(saved.body()).path("nodes").path(1).path("linkButton").path("buttonText").asString()).isEqualTo("Open link");assertThat(req(user,"POST",path+"/activate",Map.of("expectedRevision",1)).statusCode()).isEqualTo(200);
  String payload=BotRuntimeIT.payload(channel,"wamid."+UUID.randomUUID(),"923001119999","hello",false);BotRuntimeIT.deliver(payload);assertThat(BotRuntimeIT.worker.processOneReceipt()).isTrue();var changed=new HashMap<String,Object>(contact);changed.put("values",Map.of(key,"Changed later"));assertThat(req(user,"PUT",ContactMediaIT.C+"/"+json.readTree(stored.body()).path("id").asString(),changed).statusCode()).isEqualTo(200);BotRuntimeIT.deliver(payload+" ");BotRuntimeIT.drain();assertThat(fake.sent).containsExactly(channel.path("phoneNumberId").asString()+":923001119999:link:Hello Maya:Open link:https://example.com/orders/923001119999:Order 73");
 }
 @Test void rejectsInvalidActivationAndFailsOversizedResolvedFooterBeforeSending()throws Exception{
  var user=BotRuntimeIT.member;var channel=create(user);var bot=ChannelBotsIT.bot(user,channel);String path=ChannelBotsIT.F+"/"+bot.path("id").asString();
  assertThat(req(user,"PUT",path,graph(channel,0,"Hi","Open","https://localhost/secret","")).statusCode()).isEqualTo(200);assertThat(req(user,"POST",path+"/activate",Map.of("expectedRevision",1)).statusCode()).isEqualTo(400);
  assertThat(req(user,"PUT",path,graph(channel,1,"Hi","Open","https://example.com","{{custom.unknown}}" )).statusCode()).isEqualTo(200);assertThat(req(user,"POST",path+"/activate",Map.of("expectedRevision",2)).statusCode()).isEqualTo(400);
  String key="long_"+UUID.randomUUID().toString().substring(0,8);assertThat(req(user,"POST",ContactMediaIT.F,ContactMediaIT.field(key,"text",List.of())).statusCode()).isEqualTo(201);assertThat(req(user,"POST",ContactMediaIT.C,Map.of("phone","923001118888","firstName","Sam","lastName","","email","","country","","values",Map.of(key,"x".repeat(61)))).statusCode()).isEqualTo(201);
  assertThat(req(user,"PUT",path,graph(channel,2,"Hi","Open","https://example.com","{{custom."+key+"}}")).statusCode()).isEqualTo(200);assertThat(req(user,"POST",path+"/activate",Map.of("expectedRevision",3)).statusCode()).isEqualTo(200);BotRuntimeIT.deliver(BotRuntimeIT.payload(channel,"wamid."+UUID.randomUUID(),"923001118888","hello",false));BotRuntimeIT.drain();assertThat(fake.sent).isEmpty();assertThat(owner.queryForObject("SELECT status FROM public.bot_deliveries WHERE channel_id=?",String.class,UUID.fromString(channel.path("id").asString()))).isEqualTo("failed");
 }
}

package com.whatsappconnect.database;

import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.*;
import static org.assertj.core.api.Assertions.*;
import static com.whatsappconnect.database.ChannelApiIT.*;

/** Separate fixture lifecycle; reuses HTTP test helpers, never live operator data. */
class MetaWorkspaceIT {
    static final String APP="/api/workspace/meta-app",SECRET="workspace-fake-secret";
    @BeforeAll static void start() throws Exception {ChannelApiIT.start();}
    @AfterAll static void stop() throws Exception {ChannelApiIT.stop();}
    static HttpResponse<String> save(Browser b,String appId,long revision) throws Exception {
        return req(b,"PUT",APP,Map.of("appId",appId,"appSecret",SECRET,"publicBaseUrl","https://example.ngrok.app","expectedRevision",revision));
    }
    @Test void workspaceCredentialsStayEncryptedScopedAndNeverReturned() throws Exception {
        var a=browser();var b=browser();String appId=Long.toUnsignedString(UUID.randomUUID().getMostSignificantBits());
        var saved=save(a,appId,-1);assertThat(saved.statusCode()).as(saved.body()).isEqualTo(200);
        assertThat(saved.body()).doesNotContain(SECRET,"encrypted_secret");
        var data=json.readTree(saved.body());assertThat(data.path("configured").asBoolean()).isTrue();
        assertThat(data.path("callbackUrl").asString()).startsWith("https://example.ngrok.app/api/integrations/meta/webhook/");
        assertThat(data.path("verifyToken").asString()).hasSizeGreaterThan(30);
        assertThat(json.readTree(req(b,"GET",APP,null).body()).path("configured").asBoolean()).isFalse();
        assertThat(save(b,appId,-1).statusCode()).isEqualTo(409);
        assertThat(save(a,appId,-1).statusCode()).isEqualTo(409);
        String encrypted=owner.queryForObject("SELECT app_secret FROM public.meta_app_configs WHERE account_id=?",String.class,fixture.account(a.user()));
        assertThat(encrypted).doesNotContain(SECRET).startsWith("gcm1:");
        owner.update("UPDATE public.profiles SET account_role='viewer' WHERE user_id=?",a.user());
        assertThat(req(a,"GET",APP,null).statusCode()).isEqualTo(403);
        assertThat(save(a,appId,0).statusCode()).isEqualTo(403);
    }
    @Test void verifiesChallengeAndPersistsOnlySignedMappedEventsBeforeAcknowledgement() throws Exception {
        var a=browser();var channel=create(a);String phone=channel.path("phoneNumberId").asString();
        var saved=save(a,"123",-1);assertThat(saved.statusCode()).isEqualTo(200);
        var config=json.readTree(saved.body());
        String path="/api/integrations/meta/webhook/"+config.path("integrationId").asString();
        var client=HttpClient.newHttpClient();
        assertThat(request(client,"GET",path+"?hub.mode=subscribe&hub.verify_token=wrong&hub.challenge=challenge",null,false,null).statusCode()).isEqualTo(403);
        var challenge=request(client,"GET",path+"?hub.mode=subscribe&hub.verify_token="+config.path("verifyToken").asString()+"&hub.challenge=challenge",null,false,null);
        assertThat(challenge.statusCode()).isEqualTo(200);assertThat(challenge.body()).isEqualTo("challenge");
        String payload="{\"object\":\"whatsapp_business_account\",\"entry\":[{\"id\":\"789\",\"changes\":[{\"field\":\"messages\",\"value\":{\"metadata\":{\"phone_number_id\":\""+phone+"\"},\"messages\":[{\"id\":\"wamid.fake\",\"type\":\"text\",\"text\":{\"body\":\"hello\"}}]}}]}]}";
        assertThat(webhook(client,path,payload,null).statusCode()).isEqualTo(401);
        assertThat(webhook(client,path,payload,sign(payload)).statusCode()).isEqualTo(200);
        assertThat(webhook(client,path,payload,sign(payload)).statusCode()).isEqualTo(200);
        assertThat(owner.queryForObject("SELECT count(*) FROM public.meta_webhook_events WHERE account_id=?",Long.class,fixture.account(a.user()))).isEqualTo(1);
        var deliveries=new ArrayList<java.util.concurrent.CompletableFuture<Integer>>();
        for(String suffix:List.of("second","third")) {
            String body=payload.replace("wamid.fake","wamid."+suffix);
            deliveries.add(java.util.concurrent.CompletableFuture.supplyAsync(()->{try{return webhook(client,path,body,sign(body)).statusCode();}catch(Exception e){throw new RuntimeException(e);}}));
        }
        for(var delivery:deliveries)assertThat(delivery.get(15,java.util.concurrent.TimeUnit.SECONDS)).isEqualTo(200);
        assertThat(owner.queryForObject("SELECT count(*) FROM public.meta_webhook_events WHERE account_id=?",Long.class,fixture.account(a.user()))).isEqualTo(3);
        String foreign=payload.replace(phone,"999999999");
        assertThat(webhook(client,path,foreign,sign(foreign)).statusCode()).isEqualTo(400);
        assertThat(webhook(client,path,payload,"sha256="+"0".repeat(64)).statusCode()).isEqualTo(401);
        String oversized=" ".repeat(262145);
        assertThat(webhook(client,path,oversized,sign(oversized)).statusCode()).isEqualTo(413);
        var status=json.readTree(req(a,"GET",APP,null).body());assertThat(status.path("verifiedAt").isNull()).isFalse();assertThat(status.path("lastEventAt").isNull()).isFalse();
        assertThat(req(a,"PUT",APP,Map.of("appId","456","appSecret",SECRET,"publicBaseUrl","https://example.ngrok.app","expectedRevision",0)).statusCode()).isEqualTo(409);
    }
    @Test void settingsWritesRequireOriginAndCsrfAndRejectUnsafeCallbackAddresses() throws Exception {
        var b=browser();var input=Map.of("appId","987","appSecret",SECRET,"publicBaseUrl","http://localhost:8081","expectedRevision",-1);
        assertThat(req(b,"PUT",APP,input).statusCode()).isEqualTo(400);
        assertThat(request(b.client(),"PUT",APP,input,false,"http://127.0.0.1:3001").statusCode()).isEqualTo(403);
        assertThat(request(b.client(),"PUT",APP,input,true,"https://foreign.invalid").statusCode()).isEqualTo(403);
    }
    private static String sign(String value) throws Exception {
        var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
        return "sha256="+HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
    }
    private static HttpResponse<String> webhook(HttpClient client,String path,String body,String signature) throws Exception {
        var builder=HttpRequest.newBuilder(URI.create(base+path)).header("Content-Type","application/json");
        if(signature!=null)builder.header("X-Hub-Signature-256",signature);
        return client.send(builder.POST(HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());
    }
}

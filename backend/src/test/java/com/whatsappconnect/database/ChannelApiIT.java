package com.whatsappconnect.database;

import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.*;
import org.springframework.context.annotation.*;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import com.whatsappconnect.WhatsAppConnectApplication;
import com.whatsappconnect.channels.*;
import com.whatsappconnect.integrations.meta.*;
import static org.assertj.core.api.Assertions.*;

class ChannelApiIT {
    static PostgresFixture fixture;
    static ConfigurableApplicationContext app;
    static JdbcTemplate owner;
    static String base,hash;
    static final JsonMapper json=JsonMapper.builder().build();
    static final String ROOT="/api/workspace/channels",PASSWORD="Test-only-password!24",TOKEN="fixture-token-secret-0000";
    static FakeMeta fake;
    static FakeHttp http;
    public static class FakeHttp extends com.whatsappconnect.flows.http.HttpTransport {
        public volatile int status=200; public volatile byte[] body="{\"coupon\":{\"code\":\"SAVE20\"}}".getBytes(java.nio.charset.StandardCharsets.UTF_8); public volatile boolean fail; public volatile Runnable onExecute;
        public final List<Request> requests=new CopyOnWriteArrayList<>();public final List<Map<String,String>> signing=new CopyOnWriteArrayList<>();
        public void reset(){status=200;body="{\"coupon\":{\"code\":\"SAVE20\"}}".getBytes(java.nio.charset.StandardCharsets.UTF_8);fail=false;onExecute=null;requests.clear();signing.clear();}
        @Override public Response execute(Request request,Map<String,String> headers){requests.add(request);signing.add(Map.copyOf(headers));if(onExecute!=null)onExecute.run();if(fail)throw new TransportException("Controlled connection failure.");return new Response(status,body,12,"application/json");}
    }
    public static class FakeMeta implements MetaClient {
        public final java.util.List<String> sent = new java.util.concurrent.CopyOnWriteArrayList<>();
        public volatile boolean sendFails;
        public String sendButtons(String token,String phone,String recipient,String text,List<MetaClient.ReplyButton> buttons,String headerType,String source,boolean uploaded,String filename,String footer){if(sendFails)throw new ChannelFailure(502,"Ambiguous fixture send");sent.add(phone+":"+recipient+":buttons:"+text+":"+footer+(headerType==null?"":":header:"+headerType+":"+source));return "wamid.fake-"+sent.size();}
        public String sendQuestion(String token,String phone,String recipient,String text,List<String> options){if(options==null||options.isEmpty())return sendText(token,phone,recipient,text);if(sendFails)throw new ChannelFailure(502,"Ambiguous fixture send");sent.add(phone+":"+recipient+":choices:"+text+":"+String.join(",",options));return "wamid.fake-"+sent.size();}
        public String sendLinkButton(String token,String phone,String recipient,String text,String buttonText,String url,String footer){if(sendFails)throw new ChannelFailure(502,"Ambiguous fixture send");sent.add(phone+":"+recipient+":link:"+text+":"+buttonText+":"+url+":"+footer);return "wamid.fake-"+sent.size();}
        public String uploadMedia(String token,String phone,java.nio.file.Path file,String mime){if(!java.nio.file.Files.exists(file))throw new ChannelFailure(400,"Missing fixture file");return "999";}
        public String sendMedia(String token,String phone,String recipient,String type,String source,boolean uploaded,String caption,String filename){if(sendFails)throw new ChannelFailure(502,"Ambiguous fixture send");sent.add(phone+":"+recipient+":"+type+":"+source+":"+caption);return "wamid.fake-"+sent.size();}
        public String sendText(String token,String phone,String recipient,String text){if(sendFails)throw new ChannelFailure(502,"Ambiguous fixture send");sent.add(phone+":"+recipient+":"+text);return "wamid.fake-"+sent.size();}

        final Set<String> subscribed=ConcurrentHashMap.newKeySet();
        final AtomicInteger calls=new AtomicInteger(),mutations=new AtomicInteger();
        volatile CountDownLatch entered,release;
        volatile boolean fail;
        public void validateApp() {}
        public Inspection inspect(String token,String phone,String waba) {
            calls.incrementAndGet();
            if(fail||token.startsWith("bad"))throw new ChannelFailure(400,"Meta rejected this token.");
            var wait=release;
            if(wait!=null) {entered.countDown();try{if(!wait.await(8,TimeUnit.SECONDS))throw new IllegalStateException("Test timeout");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException();}}
            return new Inspection("+1 555 "+phone,"Fixture",subscribed.contains(waba));
        }
        public void subscribe(String token,String waba){mutations.incrementAndGet();subscribed.add(waba);}
        public void register(String token,String phone,String pin){mutations.incrementAndGet();}
    }
    @TestConfiguration(proxyBeanMethods=false) public static class Provider {
        @Bean @Primary FakeMeta fakeMeta(){return new FakeMeta();}
        @Bean @Primary FakeHttp fakeHttp(){return new FakeHttp();}
        @Bean @Primary MetaClientFactory fakeFactory(FakeMeta fake){return (id,secret)->fake;}
    }
    @BeforeAll static void start() throws Exception {
        fixture=new PostgresFixture();var settings=new HashMap<String,Object>();
        settings.put("wc.media.directory",java.nio.file.Path.of("../.cache/test-media").toAbsolutePath().normalize().toString());settings.put("wc.database.url",fixture.url);settings.put("server.port",0);
        settings.put("wc.meta.app-id","123");settings.put("wc.meta.app-secret","fake-secret");settings.put("wc.meta.encryption-key","ab".repeat(32));
        for(String purpose:new String[]{"migration","auth","app","worker"}) {
            settings.put("wc.database."+purpose+".username",purpose.equals("migration")?"wc_owner":"wc_"+purpose);
            settings.put("wc.database."+purpose+".password",fixture.password);
        }
        app=new SpringApplicationBuilder(WhatsAppConnectApplication.class,Provider.class).profiles("database","test")
            .initializers(ctx->ctx.getEnvironment().getPropertySources().addFirst(new MapPropertySource("channelFixture",settings))).run();
        base="http://127.0.0.1:"+((WebServerApplicationContext)app).getWebServer().getPort();
        owner=new JdbcTemplate(app.getBean("migrationDataSource",DataSource.class));
        fake=app.getBean(FakeMeta.class);http=app.getBean(FakeHttp.class);hash=app.getBean(PasswordEncoder.class).encode(PASSWORD);
    }
    @AfterAll static void stop() throws Exception {if(app!=null)app.close();if(fixture!=null)fixture.close();}
    record Browser(UUID user,HttpClient client) {}
    static Browser browser() throws Exception {
        String email=UUID.randomUUID()+"@channel-api.invalid";UUID user=fixture.user(email);
        owner.update("INSERT INTO identity.password_credentials(user_id,password_hash) VALUES(?,?)",user,hash);
        var client=HttpClient.newBuilder().cookieHandler(new CookieManager(null,CookiePolicy.ACCEPT_ALL)).build();
        var result=request(client,"POST","/api/auth/sign-in/email",Map.of("email",email,"password",PASSWORD),true,"http://127.0.0.1:3001");
        assertThat(result.statusCode()).isEqualTo(200);return new Browser(user,client);
    }
    static HttpResponse<String> request(HttpClient client,String method,String path,Object body,boolean csrf,String origin) throws Exception {
        var builder=HttpRequest.newBuilder(URI.create(base+path)).timeout(Duration.ofSeconds(20));
        if(!method.equals("GET")) {
            if(csrf) {
                var token=client.send(HttpRequest.newBuilder(URI.create(base+"/api/auth/csrf")).GET().build(),HttpResponse.BodyHandlers.ofString());
                var data=json.readTree(token.body());builder.header(data.path("headerName").asString(),data.path("token").asString());
            }
            if(origin!=null)builder.header("Origin",origin);
            builder.header("Content-Type","application/json");
        }
        return client.send(builder.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build(),HttpResponse.BodyHandlers.ofString());
    }
    static HttpResponse<String> req(Browser b,String method,String path,Object body) throws Exception {return request(b.client(),method,path,body,true,"http://127.0.0.1:3001");}
    static JsonNode create(Browser b) throws Exception {
        String phone=Long.toUnsignedString(UUID.randomUUID().getMostSignificantBits());
        var response=req(b,"POST",ROOT+"/whatsapp/manual",Map.of("name","Support","phoneNumberId",phone,"wabaId","789","accessToken",TOKEN));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);assertThat(response.body()).doesNotContain(TOKEN,"accessToken","encryptedToken");return json.readTree(response.body());
    }
    @Test void createsMultipleChannelsEncryptsCredentialsAndSupportsLifecycle() throws Exception {
        var b=browser();var a=create(b);create(b);String id=a.path("id").asString();
        var response=req(b,"GET",ROOT,null);assertThat(response.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
        var list=json.readTree(response.body());assertThat(list.path("channels").size()).isEqualTo(2);assertThat(list.path("webhookSupported").asBoolean()).isTrue();
        String stored=owner.queryForObject("SELECT access_token FROM public.whatsapp_config WHERE channel_id=?",String.class,UUID.fromString(id));
        assertThat(stored).startsWith("gcm1:").doesNotContain(TOKEN);
        var renamed=req(b,"PATCH",ROOT+"/"+id,Map.of("name","Orders","expectedRevision",0));assertThat(renamed.statusCode()).isEqualTo(200);
        assertThat(req(b,"POST",ROOT+"/"+id+"/test",Map.of("expectedRevision",0)).statusCode()).isEqualTo(409);
        var disabled=req(b,"POST",ROOT+"/"+id+"/disconnect",Map.of("expectedRevision",1));assertThat(json.readTree(disabled.body()).path("enabled").asBoolean()).isFalse();
        var tested=req(b,"POST",ROOT+"/"+id+"/test",Map.of("expectedRevision",2));assertThat(json.readTree(tested.body()).path("enabled").asBoolean()).isFalse();
        var enabled=req(b,"POST",ROOT+"/"+id+"/reconnect",Map.of("expectedRevision",3));assertThat(json.readTree(enabled.body()).path("enabled").asBoolean()).isTrue();
        assertThat(req(b,"PATCH",ROOT+"/"+id,Map.of("name","Orders","expectedRevision",4,"accessToken",TOKEN+"new")).statusCode()).isEqualTo(200);
    }
    @Test void isolatesWorkspaceAndBlocksAgentWritesBeforeProviderCalls() throws Exception {
        var a=browser();var b=browser();var channel=create(a);String path=ROOT+"/"+channel.path("id").asString();
        assertThat(json.readTree(req(b,"GET",ROOT,null).body()).path("channels").size()).isZero();
        int before=fake.calls.get();assertThat(req(b,"POST",path+"/test",Map.of("expectedRevision",0)).statusCode()).isEqualTo(404);assertThat(fake.calls.get()).isEqualTo(before);
        owner.update("UPDATE public.profiles SET account_role='agent' WHERE user_id=?",a.user());
        var list=req(a,"GET",ROOT,null);assertThat(list.statusCode()).isEqualTo(200);assertThat(list.body()).doesNotContain(TOKEN);
        assertThat(json.readTree(list.body()).path("canManage").asBoolean()).isFalse();
        before=fake.calls.get();assertThat(req(a,"POST",path+"/test",Map.of("expectedRevision",0)).statusCode()).isEqualTo(403);assertThat(fake.calls.get()).isEqualTo(before);
    }
    @Test void requiresCsrfOriginAndValidInputWithoutLeakingCredentials() throws Exception {
        var b=browser();String path=ROOT+"/whatsapp/manual";
        var input=Map.of("name","Support","phoneNumberId","123","wabaId","789","accessToken",TOKEN);
        assertThat(request(b.client(),"POST",path,input,false,"http://127.0.0.1:3001").statusCode()).isEqualTo(403);
        assertThat(request(b.client(),"POST",path,input,true,"https://foreign.invalid").statusCode()).isEqualTo(403);
        assertThat(request(b.client(),"POST",path,input,true,null).statusCode()).isEqualTo(403);
        assertThat(request(HttpClient.newHttpClient(),"GET",ROOT,null,false,null).statusCode()).isEqualTo(401);
        var invalid=req(b,"POST",path,Map.of("name","Support","phoneNumberId","https://evil.invalid","wabaId","789","accessToken",TOKEN));
        assertThat(invalid.statusCode()).isEqualTo(400);assertThat(invalid.body()).doesNotContain(TOKEN,"stackTrace");
        var c=create(b);String id=c.path("id").asString();
        assertThat(request(b.client(),"PATCH",ROOT+"/"+id,Map.of("name","No origin","expectedRevision",0),true,null).statusCode()).isEqualTo(403);
    }
    @Test void explicitSubscriptionAndRegistrationOnlyAndSafeFailedTokenReplacement() throws Exception {
        var b=browser();int before=fake.mutations.get();var c=create(b);String id=c.path("id").asString();
        assertThat(fake.mutations.get()).isEqualTo(before);
        assertThat(req(b,"POST",ROOT+"/"+id+"/subscribe",Map.of("expectedRevision",0)).statusCode()).isEqualTo(200);
        assertThat(req(b,"POST",ROOT+"/"+id+"/register",Map.of("expectedRevision",1,"pin","123456")).statusCode()).isEqualTo(200);
        assertThat(fake.mutations.get()).isEqualTo(before+2);
        var rejected=req(b,"PATCH",ROOT+"/"+id,Map.of("expectedRevision",2,"name","Still good","accessToken","bad-secret-token"));
        assertThat(rejected.statusCode()).isEqualTo(400);assertThat(rejected.body()).doesNotContain("bad-secret-token");
        assertThat(json.readTree(req(b,"GET",ROOT,null).body()).path("channels").get(0).path("revision").asLong()).isEqualTo(2);
        var badPin=req(b,"POST",ROOT+"/"+id+"/register",Map.of("expectedRevision",2,"pin","bad"));assertThat(badPin.statusCode()).isEqualTo(400);
        fake.fail=true;
        try {assertThat(req(b,"POST",ROOT+"/"+id+"/test",Map.of("expectedRevision",2)).statusCode()).isEqualTo(400);} finally {fake.fail=false;}
        assertThat(json.readTree(req(b,"GET",ROOT,null).body()).path("channels").get(0).path("connectionStatus").asString()).isEqualTo("invalid");
    }
    @Test void slowProviderCheckCannotOverwriteConcurrentDisconnect() throws Exception {
        var b=browser();var c=create(b);UUID id=UUID.fromString(c.path("id").asString());
        fake.entered=new CountDownLatch(1);fake.release=new CountDownLatch(1);
        var service=app.getBean(ChannelService.class);
        var check=CompletableFuture.supplyAsync(()->service.inspect(b.user(),id,0,"test",null));
        try {
            assertThat(fake.entered.await(5,TimeUnit.SECONDS)).isTrue();
            assertThat(req(b,"POST",ROOT+"/"+id+"/disconnect",Map.of("expectedRevision",0)).statusCode()).isEqualTo(200);
            fake.release.countDown();assertThatThrownBy(()->check.get(5,TimeUnit.SECONDS)).hasCauseInstanceOf(ChannelFailure.class);
            assertThat(owner.queryForObject("SELECT enabled FROM public.channels WHERE id=?",Boolean.class,id)).isFalse();
        } finally {fake.release.countDown();fake.release=null;}
    }
}

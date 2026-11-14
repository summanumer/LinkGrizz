package com.whatsappconnect.database;

import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.Executors;
import javax.sql.DataSource;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import com.whatsappconnect.WhatsAppConnectApplication;
import static org.assertj.core.api.Assertions.assertThat;

class RecoveryIT {
    @org.junit.jupiter.api.io.TempDir static java.nio.file.Path mailDirectory;
    static PostgresFixture fixture;
    static ConfigurableApplicationContext app;
    static JdbcTemplate owner;
    static String base;
    static final JsonMapper json=JsonMapper.builder().build();
    static final String PASSWORD="Test-only-secure-password!";
    static final String ORIGIN="http://127.0.0.1:3001";
    record Browser(HttpClient client,String token,String header) {}

    @BeforeAll static void start() throws Exception {
        fixture=new PostgresFixture(); boot(); }
    static void boot() throws Exception {
        var settings=new HashMap<String,Object>();
        settings.put("wc.mail.directory",mailDirectory.toString()); settings.put("wc.database.url",fixture.url);settings.put("server.port",0);
        for(String purpose:new String[]{"migration","auth","app","worker"}) {
            settings.put("wc.database."+purpose+".username",purpose.equals("migration")?"wc_owner":"wc_"+purpose);
            settings.put("wc.database."+purpose+".password",fixture.password);
        }
        app=new SpringApplicationBuilder(WhatsAppConnectApplication.class).profiles("database","test")
            .initializers(ctx->ctx.getEnvironment().getPropertySources().addFirst(new MapPropertySource("signupFixture",settings))).run();
        base="http://127.0.0.1:"+((WebServerApplicationContext)app).getWebServer().getPort();
        owner=new JdbcTemplate(app.getBean("migrationDataSource",DataSource.class));
    }
    @AfterAll static void stop() throws Exception {
        if(app!=null)app.close();if(fixture!=null)fixture.close();
    }
    static Browser browser() throws Exception {
        var cookies=new CookieManager(null,CookiePolicy.ACCEPT_ALL);
        var client=HttpClient.newBuilder().cookieHandler(cookies).connectTimeout(Duration.ofSeconds(5)).build();
        var response=client.send(HttpRequest.newBuilder(URI.create(base+"/api/auth/csrf")).GET().build(),HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
        assertThat(response.headers().allValues("set-cookie").toString()).contains("HttpOnly","SameSite=Lax").doesNotContain("WC_SESSION","JSESSIONID");
        var body=json.readTree(response.body());
        return new Browser(client,body.get("token").asString(),body.get("headerName").asString());
    }
    static Map<String,String> input(String email) {return Map.of("name","  Signup user  ","email",email,"password",PASSWORD);}
    static HttpResponse<String> post(Browser browser,Object body,String token,String origin) throws Exception {
        var request=HttpRequest.newBuilder(URI.create(base+"/api/auth/sign-up/email"))
            .timeout(Duration.ofSeconds(20)).header("Content-Type","application/json");
        if(token!=null)request.header(browser.header(),token);
        if(origin!=null)request.header("Origin",origin);
        String payload=body instanceof String?(String)body:json.writeValueAsString(body);
        return browser.client().send(request.POST(HttpRequest.BodyPublishers.ofString(payload)).build(),HttpResponse.BodyHandlers.ofString());
    }
    static String email(){return UUID.randomUUID()+"@signup.invalid";}
    static long[] counts(){return new long[]{owner.queryForObject("SELECT count(*) FROM identity.users",Long.class),owner.queryForObject("SELECT count(*) FROM identity.password_credentials",Long.class),owner.queryForObject("SELECT count(*) FROM public.accounts",Long.class),owner.queryForObject("SELECT count(*) FROM public.profiles",Long.class)};}
    static UUID userId(String email){return owner.queryForObject("SELECT id FROM identity.users WHERE email=?",UUID.class,email.toLowerCase(Locale.ROOT));}

    static HttpResponse<String> authPost(Browser b,String path,Object body,boolean csrf) throws Exception {
        var request=HttpRequest.newBuilder(URI.create(base+path)).header("Origin",ORIGIN).header("Content-Type","application/json");
        if(csrf)request.header(b.header(),b.token());
        return b.client().send(request.POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build(),HttpResponse.BodyHandlers.ofString());
    }
    static HttpResponse<String> get(Browser b,String path) throws Exception {
        return b.client().send(HttpRequest.newBuilder(URI.create(base+path)).GET().build(),HttpResponse.BodyHandlers.ofString());
    }
    static Browser register(String email) throws Exception {
        var b=browser();assertThat(post(b,input(email),b.token(),ORIGIN).statusCode()).isEqualTo(201);return b;
    }
    static HttpResponse<String> login(Browser b,String email,String password) throws Exception {
        return authPost(b,"/api/auth/sign-in/email",Map.of("email",email,"password",password),true);
    }
    static Browser refreshed(Browser b) throws Exception {
        var body=json.readTree(get(b,"/api/auth/csrf").body());return new Browser(b.client(),body.get("token").asString(),body.get("headerName").asString());
    }
    static HttpResponse<String> action(Browser b,String operation,Object body) throws Exception {
        return authPost(refreshed(b),"/api/auth/"+operation,body,true);
    }
    static String token(String email) throws Exception {
        try(var files=java.nio.file.Files.list(mailDirectory)) {
            for(var file:files.toList()) {
                String text=java.nio.file.Files.readString(file);
                if(text.contains("To: "+email+"\n")) {
                    var match=java.util.regex.Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(text);
                    if(match.find())return match.group(1);
                }
            }
        } throw new AssertionError("No captured link for test recipient");
    }
    @Test void resetIsSingleUseAndRevokesEverySession() throws Exception {
        String email=email();var a=register(email);assertThat(login(a,email,PASSWORD).statusCode()).isEqualTo(200);
        var b=browser();assertThat(login(b,email,PASSWORD).statusCode()).isEqualTo(200);
        var request=action(browser(),"request-password-reset",Map.of("email",email));assertThat(request.statusCode()).isEqualTo(200);
        String token=token(email);assertThat(request.body()).doesNotContain(token);
        assertThat(owner.queryForObject("SELECT token_hash FROM identity.verification_tokens WHERE user_id=?",String.class,userId(email))).doesNotContain(token);
        var result=action(browser(),"reset-password",Map.of("token",token,"newPassword","Changed-only-password!"));assertThat(result.statusCode()).isEqualTo(200);
        assertThat(action(browser(),"reset-password",Map.of("token",token,"newPassword",PASSWORD)).statusCode()).isEqualTo(400);
        assertThat(get(a,"/api/auth/get-session").statusCode()).isEqualTo(401);assertThat(get(b,"/api/auth/get-session").statusCode()).isEqualTo(401);
        assertThat(login(browser(),email,PASSWORD).statusCode()).isEqualTo(401);
        assertThat(login(browser(),email,"Changed-only-password!").statusCode()).isEqualTo(200);
    }
    @Test void verificationIsExplicitSingleUseAndDoesNotAuthenticateRecipient() throws Exception {
        String email=email();var b=register(email);assertThat(login(b,email,PASSWORD).statusCode()).isEqualTo(200);
        assertThat(action(b,"send-verification-email",Map.of()).statusCode()).isEqualTo(200);
        String token=token(email);var anonymous=browser();
        assertThat(action(anonymous,"verify-email",Map.of("token",token)).statusCode()).isEqualTo(200);
        assertThat(action(anonymous,"verify-email",Map.of("token",token)).statusCode()).isEqualTo(400);
        assertThat(get(anonymous,"/api/auth/get-session").statusCode()).isEqualTo(401);
        assertThat(json.readTree(get(b,"/api/auth/get-session").body()).get("user").get("emailVerified").asBoolean()).isTrue();
    }
    @Test void currentPasswordAndSignoutAllAreEnforced() throws Exception {
        String email=email();var b=register(email);assertThat(login(b,email,PASSWORD).statusCode()).isEqualTo(200);
        assertThat(action(b,"change-password",Map.of("currentPassword","wrong","newPassword","Changed-only-password!")).statusCode()).isEqualTo(400);
        assertThat(get(b,"/api/auth/get-session").statusCode()).isEqualTo(200);
        assertThat(action(b,"change-password",Map.of("currentPassword",PASSWORD,"newPassword","Changed-only-password!")).statusCode()).isEqualTo(200);
        assertThat(get(b,"/api/auth/get-session").statusCode()).isEqualTo(401);
        var a=browser();b=browser();assertThat(login(a,email,"Changed-only-password!").statusCode()).isEqualTo(200);assertThat(login(b,email,"Changed-only-password!").statusCode()).isEqualTo(200);
        assertThat(action(a,"revoke-sessions",Map.of()).statusCode()).isEqualTo(200);
        assertThat(get(a,"/api/auth/get-session").statusCode()).isEqualTo(401);assertThat(get(b,"/api/auth/get-session").statusCode()).isEqualTo(401);
    }
    @Test void unknownExpiredAndForeignRequestsFailSafely() throws Exception {
        String email=email();register(email);
        var unknown=action(browser(),"request-password-reset",Map.of("email",email()));var known=action(browser(),"request-password-reset",Map.of("email",email));
        assertThat(known.statusCode()).isEqualTo(200);assertThat(unknown.body()).isEqualTo(known.body());
        String token=token(email);owner.update("UPDATE identity.verification_tokens SET expires_at=now()-interval '1 minute' WHERE user_id=?",userId(email));
        assertThat(action(browser(),"reset-password",Map.of("token",token,"newPassword",PASSWORD)).statusCode()).isEqualTo(400);
        assertThat(action(browser(),"request-password-reset",Map.of("email",email,"redirectTo","https://evil.invalid")).statusCode()).isEqualTo(400);
        assertThat(authPost(browser(),"/api/auth/request-password-reset",Map.of("email",email),false).statusCode()).isEqualTo(403);
    }
    @Test void concurrentResetHasOnlyOneWinner() throws Exception {
        String email=email();register(email);action(browser(),"request-password-reset",Map.of("email",email));String token=token(email);
        var a=browser();var b=browser();try(var tasks=Executors.newVirtualThreadPerTaskExecutor()) {
            var one=tasks.submit(()->action(a,"reset-password",Map.of("token",token,"newPassword","Concurrent-one-password!")).statusCode());
            var two=tasks.submit(()->action(b,"reset-password",Map.of("token",token,"newPassword","Concurrent-two-password!")).statusCode());
            assertThat(List.of(one.get(),two.get())).containsExactlyInAnyOrder(200,400);
        }
    }
    @Test void mailFailureRollsBackTokenAndDoesNotPretendDelivery() throws Exception {
        String email=email();register(email);
        java.nio.file.Path blocked=mailDirectory.resolve("blocked-file");java.nio.file.Files.writeString(blocked,"fixture");
        var mail=new com.whatsappconnect.auth.LocalRecoveryMail(blocked,true);
        var service=new com.whatsappconnect.auth.RecoveryService(app.getBean("authDataSource",DataSource.class),app.getBean(PasswordEncoder.class),mail,ORIGIN);
        long before=owner.queryForObject("SELECT count(*) FROM identity.verification_tokens",Long.class);
        org.assertj.core.api.Assertions.assertThatThrownBy(()->service.requestReset(email,null)).isInstanceOf(com.whatsappconnect.auth.RecoveryService.MailUnavailable.class);
        assertThat(owner.queryForObject("SELECT count(*) FROM identity.verification_tokens",Long.class)).isEqualTo(before);
        var disabled=new com.whatsappconnect.auth.LocalRecoveryMail(mailDirectory,false);
        var unavailable=new com.whatsappconnect.auth.RecoveryService(app.getBean("authDataSource",DataSource.class),app.getBean(PasswordEncoder.class),disabled,ORIGIN);
        org.assertj.core.api.Assertions.assertThatThrownBy(()->unavailable.requestReset(email(),null)).isInstanceOf(com.whatsappconnect.auth.RecoveryService.MailUnavailable.class);
    }
}
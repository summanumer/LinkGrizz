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

class DashboardIT {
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
        settings.put("wc.database.url",fixture.url);settings.put("server.port",0);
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
    @Test void homeUsesTrustedIdentityAndDoesNotExposeOtherAccounts() throws Exception {
        String email=email();var a=register(email);String second=email();var b=register(second);
        owner.update("UPDATE identity.users SET name='First owner' WHERE id=?",userId(email));
        owner.update("UPDATE identity.users SET name='Other owner' WHERE id=?",userId(second));
        assertThat(login(a,email,PASSWORD).statusCode()).isEqualTo(200);assertThat(login(b,second,PASSWORD).statusCode()).isEqualTo(200);
        var response=get(a,"/api/dashboard/home?timeZone=UTC&userId="+userId(second));
        assertThat(response.statusCode()).isEqualTo(200);assertThat(response.headers().firstValue("cache-control").orElse("")).contains("no-store");
        var body=json.readTree(response.body());assertThat(body.get("displayName").asString()).isEqualTo("First owner");
        assertThat(java.time.LocalDate.parse(body.get("currentDate").asString())).isNotNull();
        assertThat(body.get("timeZone").asString()).isEqualTo("UTC");
        assertThat(response.body()).doesNotContain(second,"Other owner","password","credentialVersion");
        assertThat(json.readTree(get(b,"/api/dashboard/home").body()).get("displayName").asString()).isEqualTo("Other owner");
    }
    @Test void anonymousAndInvalidZoneAreRejected() throws Exception {
        assertThat(get(browser(),"/api/dashboard/home").statusCode()).isEqualTo(401);
        String email=email();var b=register(email);login(b,email,PASSWORD);
        var invalid=get(b,"/api/dashboard/home?timeZone=Not-A-Timezone");assertThat(invalid.statusCode()).isEqualTo(400);
        assertThat(invalid.body()).doesNotContain("ZoneRulesException","stackTrace");
    }
    @Test void everyAccountRoleCanReadItsHomeButRemovedMembershipCannot() throws Exception {
        String email=email();var b=register(email);login(b,email,PASSWORD);
        for(String role:List.of("viewer","agent","admin","owner")) {
            owner.update("UPDATE public.profiles SET account_role=?::public.account_role_enum WHERE user_id=?",role,userId(email));
            assertThat(get(b,"/api/dashboard/home").statusCode()).isEqualTo(200);
        }
        owner.update("DELETE FROM public.profiles WHERE user_id=?",userId(email));
        assertThat(get(b,"/api/dashboard/home").statusCode()).isEqualTo(401);
    }
}
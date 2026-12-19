package com.whatsappconnect.database;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import com.whatsappconnect.WhatsAppConnectApplication;
import static org.assertj.core.api.Assertions.*;

/** Owns disposable database plus fake Meta; never sends a real customer message. */
class ChannelsBrowserCheck {
    @Test void realBrowserUsesJavaChannelApiAndEncryptedPostgresStorage() throws Exception {
        try(var fixture=new PostgresFixture()) {
            var settings=new HashMap<String,Object>();
            settings.put("wc.database.url",fixture.url);settings.put("server.port",0);
            settings.put("wc.auth.allowed-origins","http://127.0.0.1:3015");
            settings.put("wc.meta.app-id","123");settings.put("wc.meta.app-secret","fake-secret");settings.put("wc.meta.encryption-key","ab".repeat(32));
            for(String purpose:new String[]{"migration","auth","app","worker"}) {
                settings.put("wc.database."+purpose+".username",purpose.equals("migration")?"wc_owner":"wc_"+purpose);
                settings.put("wc.database."+purpose+".password",fixture.password);
            }
            try(var app=new SpringApplicationBuilder(WhatsAppConnectApplication.class,ChannelApiIT.Provider.class).profiles("database","test")
                .initializers(ctx->ctx.getEnvironment().getPropertySources().addFirst(new MapPropertySource("channelBrowser",settings))).run()) {
                int port=((WebServerApplicationContext)app).getWebServer().getPort();
                Path project=Path.of("..").toAbsolutePath().normalize(),log=project.resolve(".cache/channels-browser.log");
                var builder=new ProcessBuilder("cmd.exe","/d","/c","npm.cmd","run","test:channels").directory(project.resolve("frontend").toFile())
                    .redirectErrorStream(true).redirectOutput(log.toFile());
                builder.environment().remove("CP02_TEST_ADMIN_PASSWORD");
                builder.environment().put("CHANNELS_TEST_JAVA_ORIGIN","http://127.0.0.1:"+port);
                builder.environment().put("SIGNUP_TEST_EMAIL","channel-browser-"+UUID.randomUUID()+"@test.invalid");
                var process=builder.start();
                try {assertThat(process.waitFor(180,TimeUnit.SECONDS)).as("Browser timeout: "+log).isTrue();assertThat(process.exitValue()).as("See "+log).isZero();}
                finally {if(process.isAlive())process.destroyForcibly();}
                var jdbc=new JdbcTemplate(app.getBean("migrationDataSource",DataSource.class));
                assertThat(jdbc.queryForObject("SELECT count(*) FROM public.channels",Long.class)).isEqualTo(2);
                assertThat(jdbc.queryForList("SELECT access_token FROM public.whatsapp_config",String.class)).allSatisfy(token->assertThat(token).startsWith("gcm1:").doesNotContain("browser-fake-token"));
            }
        }
    }
}

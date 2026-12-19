package com.whatsappconnect.database;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.core.env.MapPropertySource;
import com.whatsappconnect.WhatsAppConnectApplication;
import static org.assertj.core.api.Assertions.*;

class FlowsBrowserCheck {
    @Test void realBrowserCreatesAndSavesDraft() throws Exception {
        try(var fixture=new PostgresFixture()) {
            var settings=new HashMap<String,Object>();settings.put("wc.meta.app-id","123");settings.put("wc.meta.app-secret","fake-secret");settings.put("wc.meta.encryption-key","ab".repeat(32));settings.put("wc.database.url",fixture.url);settings.put("server.port","1".equals(System.getenv("FLOWS_TEST_PRODUCTION"))?18081:0);settings.put("wc.auth.allowed-origins","http://127.0.0.1:3016");
            for(String purpose:new String[]{"migration","auth","app","worker"}) {settings.put("wc.database."+purpose+".username",purpose.equals("migration")?"wc_owner":"wc_"+purpose);settings.put("wc.database."+purpose+".password",fixture.password);}
            try(var app=new SpringApplicationBuilder(WhatsAppConnectApplication.class,ChannelApiIT.Provider.class).profiles("database","test").initializers(ctx->ctx.getEnvironment().getPropertySources().addFirst(new MapPropertySource("flowBrowser",settings))).run()) {
                int port=((WebServerApplicationContext)app).getWebServer().getPort();Path project=Path.of("..").toAbsolutePath().normalize(),log=project.resolve(".cache/flows-browser.log");
                var builder=new ProcessBuilder("cmd.exe","/d","/c","npm.cmd","run","test:flows").directory(project.resolve("frontend").toFile()).redirectErrorStream(true).redirectOutput(log.toFile());
                builder.environment().remove("CP02_TEST_ADMIN_PASSWORD");builder.environment().put("FLOWS_TEST_JAVA_ORIGIN","http://127.0.0.1:"+port);builder.environment().put("SIGNUP_TEST_EMAIL","flow-browser-"+UUID.randomUUID()+"@test.invalid");
                var process=builder.start();try{assertThat(process.waitFor(300,TimeUnit.SECONDS)).as("Browser timeout: "+log).isTrue();assertThat(process.exitValue()).as("See "+log).isZero();}finally{if(process.isAlive())process.destroyForcibly();}
                try(var db=fixture.connect("wc_owner");var statement=db.createStatement();var rows=statement.executeQuery("SELECT count(*) FROM public.flows WHERE status='draft' AND revision=3")){rows.next();assertThat(rows.getInt(1)).isEqualTo(1);}
            }
        }
    }
}

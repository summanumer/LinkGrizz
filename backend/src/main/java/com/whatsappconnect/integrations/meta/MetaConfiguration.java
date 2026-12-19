package com.whatsappconnect.integrations.meta;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;

@Configuration(proxyBeanMethods=false) @Profile("database")
public class MetaConfiguration {
    public record Settings(String appId,String version,boolean appConfigured) {}
    @Bean Settings metaSettings(Environment env) {
        String app=env.getProperty("wc.meta.app-id",env.getProperty("WC_META_APP_ID",""));
        String version=env.getProperty("wc.meta.graph-version",env.getProperty("WC_META_GRAPH_VERSION","v27.0"));
        if(!version.matches("v[0-9]{1,3}\\.0"))throw new IllegalArgumentException("Invalid Meta Graph version.");
        boolean configured=app.matches("[0-9]{1,40}")&&!secret(env).isBlank();
        return new Settings(app,version,configured);
    }
    private static String secret(Environment env){return env.getProperty("wc.meta.app-secret",env.getProperty("WC_META_APP_SECRET",""));}
    @Bean CredentialCipher credentialCipher(Environment env) {
        return new CredentialCipher(env.getProperty("wc.meta.encryption-key",env.getProperty("WC_META_ENCRYPTION_KEY","")));
    }
    @Bean(destroyMethod="close") HttpClient workspaceMetaHttpClient(){return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).followRedirects(HttpClient.Redirect.NEVER).build();}
    @Bean MetaClientFactory metaClientFactory(Settings settings,HttpClient workspaceMetaHttpClient){return (id,secret)->new MetaGraphClient(workspaceMetaHttpClient,URI.create("https://graph.facebook.com/"+settings.version()+"/"),id,secret);}
    @Bean(destroyMethod="close") MetaClient metaClient(Settings settings,Environment env) {
        return new MetaGraphClient(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4))
            .followRedirects(HttpClient.Redirect.NEVER).build(),
            URI.create("https://graph.facebook.com/"+settings.version()+"/"),settings.appId(),secret(env));
    }
}

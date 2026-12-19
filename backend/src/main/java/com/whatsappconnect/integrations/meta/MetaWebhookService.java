package com.whatsappconnect.integrations.meta;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import com.whatsappconnect.channels.ChannelFailure;

/** Signature-authenticated adapter: worker access is always scoped by stored integration/account. */
@Service @Profile("database")
public class MetaWebhookService {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final CredentialCipher cipher;
    private final JsonMapper json=JsonMapper.builder().build();
    private record App(UUID account,String appId,String secret,String verify) {
        @Override public String toString(){return "App[REDACTED]";}
    }
    public MetaWebhookService(@Qualifier("workerDataSource") DataSource source,CredentialCipher cipher) {
        jdbc=new JdbcTemplate(source);transactions=new TransactionTemplate(new JdbcTransactionManager(source));this.cipher=cipher;
    }
    private App app(UUID id) {
        var rows=jdbc.query("SELECT account_id,app_id,app_secret,verify_token FROM public.meta_app_configs WHERE integration_id=? FOR NO KEY UPDATE",
            (r,n)->new App(r.getObject(1,UUID.class),r.getString(2),r.getString(3),r.getString(4)),id);
        if(rows.size()!=1)throw new ChannelFailure(404,"Webhook integration not found.");
        return rows.getFirst();
    }
    public String challenge(UUID id,String mode,String verify,String challenge) {
        return transactions.execute(status->{
            App app=app(id);
            String expected=cipher.decryptWorkspace(app.account(),"verify-token",app.verify());
            if(!"subscribe".equals(mode)||verify==null||verify.length()>200||!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),verify.getBytes(StandardCharsets.UTF_8))||challenge==null||challenge.length()>2000)
                throw new ChannelFailure(403,"Webhook verification failed.");
            jdbc.update("UPDATE public.meta_app_configs SET verified_at=now() WHERE account_id=? AND integration_id=?",app.account(),id);
            return challenge;
        });
    }
    public void receive(UUID id,byte[] raw,String signature) {
        transactions.executeWithoutResult(status->{
            App app=app(id);
            String secret=cipher.decryptWorkspace(app.account(),"app-secret",app.secret());
            if(!WebhookSignature.valid(raw,signature,secret))throw new ChannelFailure(401,"Invalid webhook signature.");
            tools.jackson.databind.JsonNode payload;
            try {payload=json.readTree(raw);}catch(Exception e){throw new ChannelFailure(400,"Invalid webhook payload.");}
            if(payload==null||!"whatsapp_business_account".equals(payload.path("object").asString(""))||!payload.path("entry").isArray()||payload.path("entry").isEmpty())
                throw new ChannelFailure(400,"Expected a WhatsApp webhook payload.");
            for(var entry:payload.path("entry")) {
                String waba=entry.path("id").asString("");
                if(!Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM public.whatsapp_config WHERE account_id=? AND meta_app_id=? AND waba_id=?)",Boolean.class,app.account(),app.appId(),waba)))
                    throw new ChannelFailure(400,"Webhook account is not connected to this workspace.");
                if(!entry.path("changes").isArray()||entry.path("changes").isEmpty())throw new ChannelFailure(400,"Webhook changes are missing.");
                for(var change:entry.path("changes")) {
                    if("messages".equals(change.path("field").asString(""))) {
                        String phone=change.path("value").path("metadata").path("phone_number_id").asString("");
                        if(!Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM public.whatsapp_config WHERE account_id=? AND meta_app_id=? AND waba_id=? AND phone_number_id=?)",Boolean.class,app.account(),app.appId(),waba,phone)))
                            throw new ChannelFailure(400,"Webhook number is not connected to this workspace.");
                    }
                }
            }
            String digest;
            try {digest=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw));}catch(Exception e){throw new IllegalStateException("SHA-256 unavailable");}
            int inserted=jdbc.update("INSERT INTO public.meta_webhook_events(account_id,integration_id,body_sha256,payload) VALUES(?,?,?,?::jsonb) ON CONFLICT(integration_id,body_sha256) DO NOTHING",app.account(),id,digest,json.writeValueAsString(payload));
            if(inserted>0)jdbc.update("UPDATE public.meta_app_configs SET last_event_at=now() WHERE account_id=? AND integration_id=?",app.account(),id);
        });
    }
}

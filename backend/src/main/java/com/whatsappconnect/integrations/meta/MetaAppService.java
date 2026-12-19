package com.whatsappconnect.integrations.meta;

import java.net.URI;
import java.security.SecureRandom;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import com.whatsappconnect.channels.ChannelFailure;
import com.whatsappconnect.database.*;
import com.whatsappconnect.database.AccountTransactions.AccountScope;

@Service @Profile("database")
public class MetaAppService {
    private final AccountTransactions accounts;
    private final CredentialCipher cipher;
    private final MetaClientFactory factory;
    private final MetaClient fallback;
    private final MetaConfiguration.Settings legacy;
    public MetaAppService(AccountTransactions accounts,CredentialCipher cipher,MetaClientFactory factory,MetaClient fallback,MetaConfiguration.Settings legacy) {
        this.accounts=accounts;this.cipher=cipher;this.factory=factory;this.fallback=fallback;this.legacy=legacy;
    }
    record Stored(UUID id,String appId,String encryptedSecret,String encryptedVerify,String base,long revision,Instant verified,Instant event) {
        @Override public String toString(){return "Stored[REDACTED]";}
    }
    public record Access(UUID account,String appId,long revision,MetaClient client) {
        @Override public String toString(){return "Access[REDACTED]";}
    }
    public record View(boolean configured,boolean encryptionReady,String appId,long revision,UUID integrationId,String publicBaseUrl,
                       String callbackUrl,String verifyToken,Instant verifiedAt,Instant lastEventAt) {
        @Override public String toString(){return "MetaAppView[verification token REDACTED]";}
    }
    private static Instant instant(ResultSet row,String field) throws SQLException {var timestamp=row.getTimestamp(field);return timestamp==null?null:timestamp.toInstant();}
    private Stored stored(AccountScope scope,boolean lock) {
        var rows=scope.jdbc().query("SELECT * FROM public.meta_app_configs WHERE account_id=?"+(lock?" FOR UPDATE":""),
            (r,n)->new Stored(r.getObject("integration_id",UUID.class),r.getString("app_id"),r.getString("app_secret"),r.getString("verify_token"),r.getString("public_base_url"),r.getLong("revision"),instant(r,"verified_at"),instant(r,"last_event_at")),scope.context().accountId());
        return rows.isEmpty()?null:rows.getFirst();
    }
    public boolean configured(AccountScope scope) {
        return cipher.ready()&&(Boolean.TRUE.equals(scope.jdbc().queryForObject("SELECT EXISTS(SELECT 1 FROM public.meta_app_status WHERE account_id=?)",Boolean.class,scope.context().accountId()))||legacy.appConfigured());
    }
    public Access access(AccountScope scope) {
        if(!cipher.ready())throw new ChannelFailure(503,"Channel encryption is not configured on the Java server.");
        var row=stored(scope,false);
        if(row==null) {
            if(legacy.appConfigured())return new Access(scope.context().accountId(),legacy.appId(),-1,fallback);
            throw new ChannelFailure(409,"Save the workspace Meta app settings before connecting a channel.");
        }
        String secret=cipher.decryptWorkspace(scope.context().accountId(),"app-secret",row.encryptedSecret());
        return new Access(scope.context().accountId(),row.appId(),row.revision(),factory.create(row.appId(),secret));
    }
    public void assertCurrent(AccountScope scope,Access access) {
        if(!scope.context().accountId().equals(access.account()))throw new ChannelFailure(409,"Workspace changed during this request. Reload and try again.");
        scope.jdbc().queryForObject("SELECT id FROM public.accounts WHERE id=? FOR SHARE",UUID.class,scope.context().accountId());
        var revisions=scope.jdbc().queryForList("SELECT revision FROM public.meta_app_configs WHERE account_id=? FOR SHARE",Long.class,scope.context().accountId());
        if(revisions.isEmpty()?access.revision()!=-1:revisions.getFirst()!=access.revision())throw new ChannelFailure(409,"Meta app settings changed during this request. Reload and check the channel again.");
    }
    public View get(UUID user) {return accounts.withAccount(user,AccountRole.ADMIN,this::view);}
    private View view(AccountScope scope) {
        var row=stored(scope,false);
        if(row==null)return new View(false,cipher.ready(),null,-1,null,null,null,null,null,null);
        String verify=cipher.decryptWorkspace(scope.context().accountId(),"verify-token",row.encryptedVerify());
        return new View(true,cipher.ready(),row.appId(),row.revision(),row.id(),row.base(),row.base()==null?null:row.base()+"/api/integrations/meta/webhook/"+row.id(),verify,row.verified(),row.event());
    }
    public View save(UUID user,String appId,String secret,String publicBase,long revision) {
        if(!cipher.ready())throw new ChannelFailure(503,"Configure the server encryption key before saving app credentials.");
        String base=base(publicBase);
        return accounts.withAccount(user,AccountRole.ADMIN,scope->{
            UUID account=scope.context().accountId();
            scope.jdbc().queryForObject("SELECT id FROM public.accounts WHERE id=? FOR NO KEY UPDATE",UUID.class,account);
            var previous=stored(scope,true);
            if((previous==null?-1:previous.revision())!=revision)throw new ChannelFailure(409,"Meta app settings changed. Reload before saving.");
            if(previous==null&&(secret==null||secret.isBlank()))throw new ChannelFailure(400,"Enter the Meta App Secret for the first configuration.");
            if(Boolean.TRUE.equals(scope.jdbc().queryForObject("SELECT EXISTS(SELECT 1 FROM public.whatsapp_config WHERE account_id=? AND meta_app_id IS NOT NULL AND meta_app_id<>?)",Boolean.class,account,appId)))
                throw new ChannelFailure(409,"Existing channels belong to a different Meta app. Keep that app identity for this workspace.");
            String encrypted=secret==null||secret.isBlank()?previous.encryptedSecret():cipher.encryptWorkspace(account,"app-secret",secret);
            if(previous==null) {
                byte[] random=new byte[32];new SecureRandom().nextBytes(random);
                String verify=Base64.getUrlEncoder().withoutPadding().encodeToString(random);
                scope.jdbc().update("INSERT INTO public.meta_app_configs(account_id,app_id,app_secret,verify_token,public_base_url) VALUES(?,?,?,?,?)",account,appId,encrypted,cipher.encryptWorkspace(account,"verify-token",verify),base);
            } else scope.jdbc().update("UPDATE public.meta_app_configs SET app_id=?,app_secret=?,public_base_url=?,revision=revision+1,verified_at=NULL WHERE account_id=?",appId,encrypted,base,account);
            scope.jdbc().update("UPDATE public.channels SET connection_status='unknown',last_connection_error=NULL,revision=revision+1 WHERE account_id=?",account);
            return view(scope);
        });
    }
    public void test(UUID user) {
        Access access=accounts.withAccount(user,AccountRole.ADMIN,this::access);
        access.client().validateApp();
        accounts.withAccount(user,AccountRole.ADMIN,s->{assertCurrent(s,access);return null;});
    }
    private static String base(String value) {
        if(value==null||value.isBlank())return null;
        try {
            URI uri=URI.create(value.strip());
            if(!"https".equals(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null||uri.getRawQuery()!=null||uri.getFragment()!=null||!Set.of("","/").contains(uri.getPath())||uri.getHost().equalsIgnoreCase("localhost")||uri.getHost().startsWith("127.")||uri.getHost().contains(":"))throw new IllegalArgumentException();
            return uri.toString().replaceAll("/+$","");
        } catch(Exception e){throw new ChannelFailure(400,"Use a public HTTPS base URL without a path, query or credentials, such as your ngrok URL.");}
    }
}

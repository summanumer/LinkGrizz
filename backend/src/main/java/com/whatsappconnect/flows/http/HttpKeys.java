package com.whatsappconnect.flows.http;

import java.security.SecureRandom;
import java.time.*;
import java.util.*;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import com.whatsappconnect.database.*;
import com.whatsappconnect.integrations.meta.CredentialCipher;
import com.whatsappconnect.shared.WorkspaceFeatureFailure;

@Service @Profile("database")
public final class HttpKeys {
 private final AccountTransactions accounts;private final JdbcTemplate jdbc;private final TransactionTemplate transactions;private final CredentialCipher cipher;
 public HttpKeys(AccountTransactions accounts,@Qualifier("workerDataSource") DataSource source,CredentialCipher cipher){this.accounts=accounts;this.jdbc=new JdbcTemplate(source);this.transactions=new TransactionTemplate(new JdbcTransactionManager(source));this.cipher=cipher;}
 public record Status(boolean canManage,boolean hasSecret,Instant previousUntil){}
 public record Secret(String secret){@Override public String toString(){return "HttpSigningSecret[REDACTED]";}}
 private record Stored(String current,String previous,Instant until){@Override public String toString(){return "HttpKeys[REDACTED]";}}
 private Stored stored(UUID account,boolean lock){var rows=jdbc.query("SELECT current_secret,previous_secret,previous_until FROM public.bot_http_signing_keys WHERE account_id=?"+(lock?" FOR UPDATE":""),(r,n)->new Stored(r.getString(1),r.getString(2),r.getTimestamp(3)==null?null:r.getTimestamp(3).toInstant()),account);return rows.isEmpty()?null:rows.getFirst();}
 private String generate(UUID account){byte[] bytes=new byte[32];new SecureRandom().nextBytes(bytes);return cipher.encryptWorkspace(account,"http-signing","whsec_"+Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));}
 private Stored ensure(UUID account){jdbc.update("INSERT INTO public.bot_http_signing_keys(account_id,current_secret) VALUES(?,?) ON CONFLICT(account_id) DO NOTHING",account,generate(account));return stored(account,true);}
 public Status status(UUID user){return accounts.withAccount(user,AccountRole.AGENT,s->{var row=stored(s.context().accountId(),false);return new Status(s.context().role().ordinal()>=AccountRole.ADMIN.ordinal(),row!=null,row==null?null:row.until());});}
 public Secret reveal(UUID user){return accounts.withAccount(user,AccountRole.ADMIN,s->transactions.execute(tx->{var row=ensure(s.context().accountId());return new Secret(cipher.decryptWorkspace(s.context().accountId(),"http-signing",row.current()));}));}
 public Status rotate(UUID user){return accounts.withAccount(user,AccountRole.ADMIN,s->transactions.execute(tx->{UUID account=s.context().accountId();int created=jdbc.update("INSERT INTO public.bot_http_signing_keys(account_id,current_secret) VALUES(?,?) ON CONFLICT(account_id) DO NOTHING",account,generate(account));var row=stored(account,true);if(created==1)return new Status(true,true,null);Instant now=Instant.now();if(row.until()!=null&&row.until().isAfter(now))throw new WorkspaceFeatureFailure(409,"The previous signing secret remains valid until "+row.until()+". Replace it after this grace period.");Instant until=now.plus(Duration.ofHours(24));jdbc.update("UPDATE public.bot_http_signing_keys SET previous_secret=current_secret,previous_until=?,current_secret=? WHERE account_id=?",java.sql.Timestamp.from(until),generate(account),account);return new Status(true,true,until);}));}
 public Map<String,String> headers(UUID account,UUID call,byte[] body){return transactions.execute(tx->{var row=ensure(account);String current=cipher.decryptWorkspace(account,"http-signing",row.current());String previous=row.until()!=null&&row.until().isAfter(Instant.now())?cipher.decryptWorkspace(account,"http-signing",row.previous()):null;return signed(call,body,current,previous);});}
 private Map<String,String> signed(UUID call,byte[] body,String current,String previous){return HttpSigning.headers(current,previous,call,Instant.now(),body);}
}

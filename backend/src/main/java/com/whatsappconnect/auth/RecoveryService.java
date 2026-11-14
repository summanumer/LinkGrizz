package com.whatsappconnect.auth;
import java.net.URI;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Single-use lifecycle uses explicit wc_auth transactions and locks, reusing V1 tables. */
public final class RecoveryService {
    public static final class InvalidLink extends RuntimeException {}
    public static final class WrongPassword extends RuntimeException {}
    public static final class MailUnavailable extends RuntimeException {}
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final PasswordEncoder passwords;
    private final RecoveryMail mail;
    private final String origin;
    private final SecureRandom random=new SecureRandom();
    public RecoveryService(DataSource source,PasswordEncoder passwords,RecoveryMail mail,String origin) {
        this.jdbc=new JdbcTemplate(source);this.transactions=new TransactionTemplate(new JdbcTransactionManager(source));
        this.passwords=passwords;this.mail=mail;
        URI url=URI.create(origin);
        if(!Set.of("http","https").contains(url.getScheme())||url.getHost()==null||url.getUserInfo()!=null||url.getQuery()!=null||url.getFragment()!=null||!(url.getPath().isEmpty()||url.getPath().equals("/")))
            throw new IllegalArgumentException("Configure a frontend origin without credentials, paths or queries");
        this.origin=origin.endsWith("/")?origin.substring(0,origin.length()-1):origin;
    }
    public void requestReset(String email,String redirect) {
        if(redirect!=null&&!redirect.equals(origin+"/reset-password"))throw new InvalidLink();
        mail.checkAvailable();
        transactions.executeWithoutResult(status->{
            var users=jdbc.query("SELECT id FROM identity.users WHERE lower(email)=? FOR UPDATE",(row,n)->row.getObject(1,UUID.class),email.strip().toLowerCase(Locale.ROOT));
            if(users.size()==1)issue(users.getFirst(),"password_reset",Duration.ofMinutes(30),"/reset-password","Reset your password");
        });
    }
    public void requestVerification(UUID user) {
        mail.checkAvailable();
        transactions.executeWithoutResult(status->{
            lock(user);
            if(!Boolean.TRUE.equals(jdbc.queryForObject("SELECT email_verified FROM identity.users WHERE id=?",Boolean.class,user)))
                issue(user,"email_verification",Duration.ofHours(24),"/verify-email","Verify your email");
        });
    }
    private void lock(UUID user){jdbc.queryForObject("SELECT id FROM identity.users WHERE id=? FOR UPDATE",UUID.class,user);}
    private void issue(UUID user,String purpose,Duration lifetime,String path,String subject) {
        String email=jdbc.queryForObject("SELECT email FROM identity.users WHERE id=?",String.class,user);
        byte[] bytes=new byte[32];random.nextBytes(bytes);String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        jdbc.update("UPDATE identity.verification_tokens SET consumed_at=now() WHERE user_id=? AND purpose=? AND consumed_at IS NULL",user,purpose);
        jdbc.update("INSERT INTO identity.verification_tokens(user_id,purpose,token_hash,payload,expires_at) VALUES(?,?,?,jsonb_build_object('email',CAST(? AS text)),?)",
            user,purpose,digest(token),email,java.sql.Timestamp.from(Instant.now().plus(lifetime)));
        mail.send(email,subject,origin+path+"#token="+token);
    }
    private UUID consume(String token,String purpose) {
        if(token==null||!token.matches("[A-Za-z0-9_-]{43}"))throw new InvalidLink();
        String hash=digest(token);
        var users=jdbc.query("SELECT user_id FROM identity.verification_tokens WHERE token_hash=? AND purpose=?",(row,n)->row.getObject(1,UUID.class),hash,purpose);
        if(users.size()!=1)throw new InvalidLink();
        UUID user=users.getFirst();lock(user);
        int changed=jdbc.update("""
            UPDATE identity.verification_tokens t SET consumed_at=now()
            WHERE token_hash=? AND purpose=? AND consumed_at IS NULL AND expires_at>now()
              AND payload->>'email'=(SELECT email FROM identity.users WHERE id=t.user_id)
            """,hash,purpose);
        if(changed!=1)throw new InvalidLink();return user;
    }
    public void reset(String token,String password) {
        PasswordPolicy.validate(password);String hash=passwords.encode(password);
        transactions.executeWithoutResult(status->{UUID user=consume(token,"password_reset");replacePassword(user,hash);});
    }
    public void verify(String token) {
        transactions.executeWithoutResult(status->{UUID user=consume(token,"email_verification");jdbc.update("UPDATE identity.users SET email_verified=true,updated_at=now() WHERE id=?",user);});
    }
    public void changePassword(UUID user,String current,String next) {
        PasswordPolicy.validate(next);String hash=passwords.encode(next);
        transactions.executeWithoutResult(status->{
            lock(user);String existing=jdbc.queryForObject("SELECT password_hash FROM identity.password_credentials WHERE user_id=?",String.class,user);
            if(current==null||current.getBytes(StandardCharsets.UTF_8).length>72||!passwords.matches(current,existing))throw new WrongPassword();
            replacePassword(user,hash);
        });
    }
    private void replacePassword(UUID user,String hash) {
        jdbc.update("UPDATE identity.password_credentials SET password_hash=? WHERE user_id=?",hash,user);
        jdbc.update("UPDATE identity.verification_tokens SET consumed_at=now() WHERE user_id=? AND purpose='password_reset' AND consumed_at IS NULL",user);
        revokeLocked(user);
    }
    public void revoke(UUID user){transactions.executeWithoutResult(status->{lock(user);revokeLocked(user);});}
    private void revokeLocked(UUID user) {
        // Existing timestamp doubles as a session generation; stale requests cannot regain access.
        jdbc.update("UPDATE identity.password_credentials SET updated_at=greatest(clock_timestamp(),updated_at+interval '1 microsecond') WHERE user_id=?",user);
        jdbc.update("DELETE FROM identity.spring_session WHERE principal_name=?",user.toString());
    }
    private static String digest(String token) {
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException("SHA-256 unavailable");}
    }
}

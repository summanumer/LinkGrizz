package com.whatsappconnect.integrations.meta;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.spec.*;
import com.whatsappconnect.channels.ChannelFailure;

/** Tokens must be recoverable by the server. Account/channel AAD prevents swaps. */
public final class CredentialCipher {
    private final byte[] key;
    private final SecureRandom random = new SecureRandom();
    public CredentialCipher(String hex) {
        if (hex == null || hex.isBlank()) { key=null; return; }
        if (!hex.matches("[a-fA-F0-9]{64}")) throw new IllegalArgumentException("Meta encryption key must be 64 hexadecimal characters.");
        key=HexFormat.of().parseHex(hex);
    }
    public boolean ready() { return key!=null; }
    private Cipher cipher(int mode,String context,byte[] iv) throws Exception {
        if (!ready()) throw new ChannelFailure(503,"Channel encryption is not configured on the Java server.");
        var cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
        cipher.updateAAD(context.getBytes(StandardCharsets.UTF_8));
        return cipher;
    }
    public String encrypt(UUID account,UUID channel,String secret) { return encryptContext("channel:"+account+":"+channel,secret); }
    public String encryptWorkspace(UUID account,String purpose,String secret) {return encryptContext("workspace-meta:"+account+":"+purpose,secret);}
    private String encryptContext(String context,String secret) {
        byte[] iv=new byte[12];random.nextBytes(iv);
        try {
            byte[] encrypted=cipher(Cipher.ENCRYPT_MODE,context,iv).doFinal(secret.getBytes(StandardCharsets.UTF_8));
            return "gcm1:"+Base64.getEncoder().encodeToString(iv)+":"+Base64.getEncoder().encodeToString(encrypted);
        } catch (ChannelFailure e) {throw e;} catch (Exception e) {throw new ChannelFailure(503,"Unable to protect the channel credential.");}
    }
    public String decrypt(UUID account,UUID channel,String value) {return decryptContext("channel:"+account+":"+channel,value);}
    public String decryptWorkspace(UUID account,String purpose,String value) {return decryptContext("workspace-meta:"+account+":"+purpose,value);}
    private String decryptContext(String context,String value) {
        try {
            String[] parts=value.split(":",-1);
            if(parts.length!=3||!parts[0].equals("gcm1"))throw new IllegalArgumentException();
            byte[] iv=Base64.getDecoder().decode(parts[1]);if(iv.length!=12)throw new IllegalArgumentException();
            return new String(cipher(Cipher.DECRYPT_MODE,context,iv).doFinal(Base64.getDecoder().decode(parts[2])),StandardCharsets.UTF_8);
        } catch (Exception e) {throw new ChannelFailure(503,"Stored credential cannot be opened. Restore the server encryption key or replace this channel's token.");}
    }
}

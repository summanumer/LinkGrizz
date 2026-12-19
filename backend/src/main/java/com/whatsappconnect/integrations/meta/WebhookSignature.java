package com.whatsappconnect.integrations.meta;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class WebhookSignature {
    private WebhookSignature() {}
    public static boolean valid(byte[] body,String header,String secret) {
        if(header==null||!header.matches("sha256=[a-fA-F0-9]{64}")||secret==null||secret.isBlank())return false;
        try {
            var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
            return MessageDigest.isEqual(mac.doFinal(body),HexFormat.of().parseHex(header.substring(7)));
        } catch(Exception e){return false;}
    }
}

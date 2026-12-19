package com.whatsappconnect.flows.http;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
/** Signs the exact wire body, independently of JSON serialization. */
public final class HttpSigning {
 private HttpSigning() {}
 public static Map<String,String> headers(String current,String previous,UUID call,Instant now,byte[] body) {
  String timestamp=Long.toString(now.getEpochSecond());
  byte[] prefix=(timestamp+"."+call+".").getBytes(StandardCharsets.UTF_8);
  String signatures="v1="+sign(current,prefix,body);
  if(previous!=null&&!previous.isBlank())signatures+=",v1="+sign(previous,prefix,body);
  return Map.of("X-WhatsApp-Connect-Id",call.toString(),"X-WhatsApp-Connect-Timestamp",timestamp,
    "X-WhatsApp-Connect-Signature",signatures,"Idempotency-Key",call.toString());
 }
 private static String sign(String secret,byte[] prefix,byte[] body) {
  if(secret==null||!secret.startsWith("whsec_"))throw new IllegalArgumentException("A signing secret is required.");
  try {var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));mac.update(prefix);return HexFormat.of().formatHex(mac.doFinal(body));}
  catch(java.security.GeneralSecurityException e){throw new IllegalStateException("Request signing is unavailable.");}
 }
}

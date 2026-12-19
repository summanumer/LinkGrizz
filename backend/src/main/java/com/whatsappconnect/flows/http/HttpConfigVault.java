package com.whatsappconnect.flows.http;

import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import com.whatsappconnect.integrations.meta.CredentialCipher;
import com.whatsappconnect.shared.WorkspaceFeatureFailure;

/** Credentials remain bound to their precise configuration slot, including masked editor round trips. */
@Service @Profile("database")
public final class HttpConfigVault {
 private static final String STORED="httpenc:", HANDLE="httphandle:";
 private final CredentialCipher cipher;
 public HttpConfigVault(CredentialCipher cipher){this.cipher=cipher;}
 public HttpConfig seal(UUID account,UUID flow,String node,HttpConfig config){return transform(account,flow,node,config,0);}
 public HttpConfig open(UUID account,UUID flow,String node,HttpConfig config){return transform(account,flow,node,config,1);}
 public HttpConfig masked(UUID account,UUID flow,String node,HttpConfig config){return transform(account,flow,node,config,2);}
 private HttpConfig transform(UUID account,UUID flow,String node,HttpConfig c,int mode){
  if(c==null)return null;
  if(c.url()==null||c.headers().stream().anyMatch(h->h==null||h.name()==null||h.value()==null))throw new WorkspaceFeatureFailure(400,"Complete the HTTP address and header values.");
  var headers=new ArrayList<HttpConfig.Header>();
  for(var h:c.headers())headers.add(new HttpConfig.Header(h.name(),value(account,flow,node,"header:"+h.name().toLowerCase(Locale.ROOT),h.value(),mode)));
  String url=c.url();int query=url.indexOf('?');
  if(query>=0){var parts=url.substring(query+1).split("&",-1);for(int i=0;i<parts.length;i++){int equals=parts[i].indexOf('=');if(equals>=0)parts[i]=parts[i].substring(0,equals+1)+value(account,flow,node,"query:"+i+":"+parts[i].substring(0,equals),parts[i].substring(equals+1),mode);else parts[i]=bare(account,flow,node,i,parts[i],mode);}url=url.substring(0,query+1)+String.join("&",parts);}
  return new HttpConfig(c.method(),url,List.copyOf(headers),c.bodyType(),c.body(),c.retry(),c.mappings(),c.successNodeKey(),c.failureNodeKey());
 }
 private String bare(UUID account,UUID flow,String node,int index,String segment,int mode){
  if(segment.isEmpty())return segment;
  String encoded=segment.startsWith(STORED+"bare:")?STORED:segment.startsWith(HANDLE+"bare:")?HANDLE:null;
  String raw=segment;
  if(encoded!=null){try{raw=encoded+new String(Base64.getUrlDecoder().decode(segment.substring((encoded+"bare:").length())),java.nio.charset.StandardCharsets.UTF_8);}catch(IllegalArgumentException e){throw new WorkspaceFeatureFailure(400,"Replace this invalid protected HTTP query value.");}}
  String transformed=value(account,flow,node,"query-bare:"+index,raw,mode);
  String prefix=transformed.startsWith(STORED)?STORED:transformed.startsWith(HANDLE)?HANDLE:null;
  return prefix==null?transformed:prefix+"bare:"+encode(transformed.substring(prefix.length()));
 }
 private String value(UUID account,UUID flow,String node,String slot,String value,int mode){
  if(value==null||value.isEmpty())return value;
  String purpose="http-config:"+flow+":"+encode(node)+":"+encode(slot);
  boolean encrypted=value.startsWith(STORED)||value.startsWith(HANDLE);
  String ciphertext=encrypted?value.substring(value.indexOf(':')+1):null;
  try{
   if(mode==0){if(encrypted){cipher.decryptWorkspace(account,purpose,ciphertext);return STORED+ciphertext;}if(variableOnly(value))return value;return STORED+cipher.encryptWorkspace(account,purpose,value);}
   if(!encrypted)return value;
   String plain=cipher.decryptWorkspace(account,purpose,ciphertext);
   return mode==1?plain:HANDLE+ciphertext;
  }catch(RuntimeException e){throw new WorkspaceFeatureFailure(400,"This protected HTTP value cannot be used here. Reveal or replace it in its original step.");}
 }
 private static String encode(String value){return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
 private static boolean variableOnly(String value){return value.matches("(?:\\{\\{[^{}]+}})+");}
}

package com.whatsappconnect.flows.http;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.whatsappconnect.integrations.meta.CredentialCipher;
class HttpConfigVaultTest {
 private final HttpConfigVault vault=new HttpConfigVault(new CredentialCipher("ab".repeat(32)));
 private final UUID account=UUID.randomUUID(),flow=UUID.randomUUID();
 private HttpConfig input(){return new HttpConfig("POST","https://example.com/api?token=private&name={{contact.first_name}}",List.of(new HttpConfig.Header("Authorization","Bearer private"),new HttpConfig.Header("X-Name","{{contact.first_name}}")),"contact","",false,List.of(),"success","failure");}
 @Test void protectsAndBindsLiteralCredentialsWhileKeepingVariableReferences(){
  var input=input();var stored=vault.seal(account,flow,"http",input);assertFalse(stored.url().contains("private"));assertFalse(stored.headers().getFirst().value().contains("private"));
  var masked=vault.masked(account,flow,"http",stored);assertEquals(input,vault.open(account,flow,"http",vault.seal(account,flow,"http",masked)));
  assertEquals("{{contact.first_name}}",masked.headers().get(1).value());
  assertThrows(RuntimeException.class,()->vault.seal(account,flow,"other",masked));assertThrows(RuntimeException.class,()->vault.seal(UUID.randomUUID(),flow,"http",masked));assertThrows(RuntimeException.class,()->vault.seal(account,UUID.randomUUID(),"http",masked));
 }
 @Test void protectsBareQuerySegmentsAndPreservesTheirExactWireForm(){
  for(String query:List.of("literal-secret","api-key&x=y","literal-secret&&flag&x=y")){
   var plain=new HttpConfig("POST","https://example.com/api?"+query,List.of(),"contact","",false,List.of(),"success","failure");var stored=vault.seal(account,flow,"http",plain);assertFalse(stored.url().contains("literal-secret"));assertFalse(stored.url().contains("api-key"));assertFalse(stored.url().contains("flag"));
   var masked=vault.masked(account,flow,"http",stored);assertEquals(plain,vault.open(account,flow,"http",vault.seal(account,flow,"http",masked)));assertThrows(RuntimeException.class,()->vault.seal(account,flow,"other",masked));
  }
 }
 @Test void removingEarlierMaskedHeaderRetainsTheRemainingSecret(){
  var plain=new HttpConfig("POST","https://example.com/api",List.of(new HttpConfig.Header("X-First","first-secret"),new HttpConfig.Header("Authorization","second-secret")),"contact","",false,List.of(),"success","failure");var masked=vault.masked(account,flow,"http",vault.seal(account,flow,"http",plain));var reduced=new HttpConfig("POST",masked.url(),List.of(masked.headers().get(1)),"contact","",false,List.of(),"success","failure");assertEquals(List.of(plain.headers().get(1)),vault.open(account,flow,"http",vault.seal(account,flow,"http",reduced)).headers());
 }
 @Test void rejectsCredentialRebindingToAnotherHeaderOrQuerySlot(){
  var masked=vault.masked(account,flow,"http",vault.seal(account,flow,"http",input()));
  var renamed=new HttpConfig(masked.method(),masked.url(),List.of(new HttpConfig.Header("X-Secret",masked.headers().getFirst().value())),masked.bodyType(),masked.body(),false,List.of(),"success","failure");
  assertThrows(RuntimeException.class,()->vault.seal(account,flow,"http",renamed));
  var query=new HttpConfig(masked.method(),masked.url().replace("?token=","?other="),masked.headers(),masked.bodyType(),masked.body(),false,List.of(),"success","failure");
  assertThrows(RuntimeException.class,()->vault.seal(account,flow,"http",query));
 }
}

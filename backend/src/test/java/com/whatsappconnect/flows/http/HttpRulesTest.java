package com.whatsappconnect.flows.http;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
class HttpRulesTest {
 static HttpConfig config(String method,String url,String body,List<HttpConfig.Mapping> mappings){return new HttpConfig(method,url,List.of(),"custom",body,false,mappings,"ok","bad");}
 @Test void interpolationEscapesJsonStringValuesAndRejectsMissingValues(){
  var c=config("POST","https://example.com/hook","{\"name\":\"{{contact.full_name}}\",\"n\":2}",List.of());
  var r=HttpRules.prepare(c,Map.of("contact.full_name","A\"\nB"),Map.of());
  assertThat(new String(r.body(),StandardCharsets.UTF_8)).isEqualTo("{\"name\":\"A\\\"\\nB\",\"n\":2}");
  assertThatThrownBy(()->HttpRules.prepare(c,Map.of(),Map.of())).hasMessageContaining("value");
 }
 @Test void headAndGetOmitBody(){for(String m:List.of("GET","HEAD"))assertThat(HttpRules.prepare(config(m,"https://example.com","invalid ignored",List.of()),Map.of(),Map.of()).body()).isEmpty();}
 @Test void extractsOnlyBoundedNonNullScalars(){
  var c=config("POST","https://example.com","{}",List.of(new HttpConfig.Mapping("items[0].id","variable","id"),new HttpConfig.Mapping("ok","custom","flag")));
  assertThat(HttpRules.extract(c,"{\"items\":[{\"id\":12}],\"ok\":true}".getBytes(StandardCharsets.UTF_8))).containsExactlyInAnyOrderEntriesOf(Map.of("variable:id","12","custom:flag","true"));
  for(String b:List.of("{}","{\"items\":[{\"id\":null}],\"ok\":true}","not json"))assertThatThrownBy(()->HttpRules.extract(c,b.getBytes(StandardCharsets.UTF_8))).isInstanceOf(IllegalArgumentException.class);
 }
 @Test void validatesHeadersDestinationsAndPathGrammar(){
  for(String h:List.of("Host","Content-Length","Connection","X-WhatsApp-Connect-Signature","Idempotency-Key","Cookie\r\nx")){
   var c=new HttpConfig("POST","https://example.com",List.of(new HttpConfig.Header(h,"x")),"contact","",false,List.of(),"ok","bad");assertThatThrownBy(()->HttpRules.prepare(c,Map.of(),Map.of())).isInstanceOf(IllegalArgumentException.class);
  }
  for(String p:List.of("$.x","items[*]","a..b","a[-1]","a[999999999999999999]"))assertThatThrownBy(()->HttpRules.validate(config("POST","https://example.com","{}",List.of(new HttpConfig.Mapping(p,"variable","x"))))).isInstanceOf(IllegalArgumentException.class);
 }
 @Test void rejectsUnsafeUrlShapesAndAddresses() throws Exception {
  for(String u:List.of("http://example.com","https://user:password@example.com","https://example.com/#x","https://127.0.0.1","https://[::1]","https://169.254.169.254","https://2130706433"))assertThatThrownBy(()->HttpRules.prepare(config("GET",u,"",List.of()),Map.of(),Map.of())).isInstanceOf(IllegalArgumentException.class);
  for(String ip:List.of("0.0.0.0","10.0.0.1","100.64.0.1","127.0.0.1","169.254.1.1","172.16.0.1","192.168.1.1","192.0.2.1","198.18.0.1","224.0.0.1","240.0.0.1","::","::1","fc00::1","fe80::1","2001:db8::1","ff02::1"))assertThat(HttpTransport.isPublic(java.net.InetAddress.getByName(ip))).as(ip).isFalse();
  assertThat(HttpTransport.isPublic(java.net.InetAddress.getByName("8.8.8.8"))).isTrue();
 }
 @Test void emptyMappingAcceptsNonJsonAndBodyCapsApply(){
  assertThat(HttpRules.extract(config("GET","https://example.com","",List.of()),new byte[0])).isEmpty();
  assertThatThrownBy(()->HttpRules.prepare(config("POST","https://example.com","\""+"a".repeat(262145)+"\"",List.of()),Map.of(),Map.of())).isInstanceOf(IllegalArgumentException.class);
 }
 @Test void rejectsTrailingJsonDocuments(){
  assertThatThrownBy(()->HttpRules.prepare(config("POST","https://example.com","{} {}",List.of()),Map.of(),Map.of())).isInstanceOf(IllegalArgumentException.class);
 }
 @Test void hmacUsesExactBodyAndIncludesPreviousSignature(){
  UUID id=UUID.fromString("00000000-0000-0000-0000-000000000001");
  var h=HttpSigning.headers("whsec_test",null,id,Instant.ofEpochSecond(123),"{}".getBytes(StandardCharsets.UTF_8));
  assertThat(h).containsEntry("X-WhatsApp-Connect-Id",id.toString()).containsEntry("X-WhatsApp-Connect-Timestamp","123").containsEntry("Idempotency-Key",id.toString());
  assertThat(h.get("X-WhatsApp-Connect-Signature")).isEqualTo("v1=33d9f7674c3dc61e0426a574d86b6ef179b6dab537bc700bc1cf31cd9afe8302");
  assertThat(HttpSigning.headers("whsec_test","whsec_old",id,Instant.ofEpochSecond(123),"{}".getBytes(StandardCharsets.UTF_8)).get("X-WhatsApp-Connect-Signature")).startsWith(h.get("X-WhatsApp-Connect-Signature")+",").contains("v1=");
 }
}

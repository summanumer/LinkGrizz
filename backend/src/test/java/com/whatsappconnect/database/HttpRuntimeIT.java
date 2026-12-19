package com.whatsappconnect.database;
import java.util.*;

import org.junit.jupiter.api.*;
import tools.jackson.databind.JsonNode;
import com.whatsappconnect.flows.http.HttpWorker;
import static com.whatsappconnect.database.ChannelApiIT.*;
import static org.assertj.core.api.Assertions.*;

/** Real transactions and signed inbound events; HTTP and Meta side effects are controlled fakes. */
class HttpRuntimeIT {
 static HttpWorker worker;
 @BeforeAll static void boot()throws Exception{BotRuntimeIT.boot();worker=app.getBean(HttpWorker.class);}
 @AfterAll static void close()throws Exception{BotRuntimeIT.close();}
 @BeforeEach void reset(){http.reset();fake.sent.clear();fake.sendFails=false;}
 record Scenario(JsonNode channel,UUID flow,String path,String phone){}
 static Scenario active(List<Map<String,String>> mappings,boolean retry,String success)throws Exception{
  var member=BotRuntimeIT.member;var ch=create(member);var bot=ChannelBotsIT.bot(member,ch);String path=ChannelBotsIT.F+"/"+bot.path("id").asString();var cfg=new LinkedHashMap<>(HttpApiIT.config());cfg.put("mappings",mappings);cfg.put("retry",retry);cfg.put("successNodeKey","success");cfg.put("failureNodeKey","failure");
  var graph=new HashMap<>(ChannelBotsIT.graph(ch,0,""));graph.put("nodes",List.of(node("start","start","","before"),node("before","send_message","Before HTTP","http"),Map.of("key","http","type","http_request","text","","nextNodeKey","","x",400,"y",0,"httpRequest",cfg),node("success","send_message",success,"end"),node("failure","send_message","HTTP failed","end"),node("end","end","","")));
  var saved=req(member,"PUT",path,graph);assertThat(saved.statusCode()).as(saved.body()).isEqualTo(200);var activated=req(member,"POST",path+"/activate",Map.of("expectedRevision",1));assertThat(activated.statusCode()).as(activated.body()).isEqualTo(200);
  return new Scenario(ch,UUID.fromString(bot.path("id").asString()),path,"92300"+Long.toString(Math.abs(UUID.randomUUID().getLeastSignificantBits()%10000000L)+10000000L));
 }
 static Map<String,Object> node(String key,String type,String text,String next){return Map.of("key",key,"type",type,"text",text,"nextNodeKey",next,"x",0,"y",0);}
 static void inbound(Scenario s,String id)throws Exception{BotRuntimeIT.deliver(BotRuntimeIT.payload(s.channel(),id,s.phone(),"hello",false));BotRuntimeIT.drain();}
 static String status(Scenario s){return owner.queryForObject("SELECT status FROM public.bot_http_calls WHERE flow_id=?",String.class,s.flow());}
 static Map<String,String> coupon(){return Map.of("path","coupon.code","target","variable","name","coupon");}
 @Test void sendsPriorSegmentThenSignedHttpThenSuccessAndDeduplicatesInbound()throws Exception{
  var s=active(List.of(coupon()),false,"Coupon {{flow.coupon}}");String id="wamid."+UUID.randomUUID();inbound(s,id);assertThat(fake.sent).hasSize(1);assertThat(fake.sent.getFirst()).endsWith(":Before HTTP");assertThat(http.requests).isEmpty();assertThat(status(s)).isEqualTo("pending");
  assertThat(worker.processOne()).isTrue();assertThat(http.requests).hasSize(1);assertThat(http.requests.getFirst().headers().get("Authorization")).isEqualTo("Bearer private-header");assertThat(http.requests.getFirst().url()).contains("key=private-value");assertThat(http.signing.getFirst()).containsKeys("Idempotency-Key","X-WhatsApp-Connect-Signature");BotRuntimeIT.drain();assertThat(status(s)).isEqualTo("success");assertThat(fake.sent).hasSize(2);assertThat(fake.sent.getLast()).endsWith(":Coupon SAVE20");assertThat(owner.queryForObject("SELECT snapshot FROM public.bot_http_calls WHERE flow_id=?",String.class,s.flow())).isNull();
  inbound(s,id);assertThat(worker.processOne()).isFalse();assertThat(http.requests).hasSize(1);assertThat(fake.sent).hasSize(2);
 }
 @Test void nonSuccessUsesFailureAndDoesNotExposeMappedVariables()throws Exception{
  var s=active(List.of(coupon()),false,"Coupon {{flow.coupon}}");http.status=422;inbound(s,"wamid."+UUID.randomUUID());assertThat(worker.processOne()).isTrue();BotRuntimeIT.drain();assertThat(status(s)).isEqualTo("failure");assertThat(fake.sent.getLast()).endsWith(":HTTP failed");assertThat(owner.queryForObject("SELECT http_status FROM public.bot_http_calls WHERE flow_id=?",Integer.class,s.flow())).isEqualTo(422);
 }
 @Test void pauseCancelsPendingRequestAndLateResultCannotSendOrMap()throws Exception{
  var s=active(List.of(coupon()),false,"Coupon {{flow.coupon}}");inbound(s,"wamid."+UUID.randomUUID());assertThat(req(BotRuntimeIT.member,"POST",s.path()+"/pause",Map.of("expectedRevision",2)).statusCode()).isEqualTo(200);worker.processOne();BotRuntimeIT.drain();assertThat(http.requests).isEmpty();assertThat(status(s)).isEqualTo("cancelled");assertThat(fake.sent).hasSize(1);
  var late=active(List.of(coupon()),false,"Coupon {{flow.coupon}}");inbound(late,"wamid."+UUID.randomUUID());http.onExecute=()->owner.update("UPDATE public.flows SET status='draft',revision=revision+1 WHERE id=?",late.flow());worker.processOne();BotRuntimeIT.drain();assertThat(status(late)).isEqualTo("cancelled");assertThat(fake.sent).hasSize(2);
 }
 @Test void retryUsesStableRequestAndIdempotencyKeyAtMostTwice()throws Exception{
  var s=active(List.of(coupon()),true,"Coupon {{flow.coupon}}");http.status=503;inbound(s,"wamid."+UUID.randomUUID());assertThat(worker.processOne()).isTrue();owner.update("UPDATE public.bot_http_calls SET available_at=now()-interval '1 second' WHERE flow_id=?",s.flow());worker.processOne();BotRuntimeIT.drain();assertThat(http.requests).hasSize(2);assertThat(http.requests.get(0).body()).isEqualTo(http.requests.get(1).body());assertThat(http.signing.get(0).get("Idempotency-Key")).isEqualTo(http.signing.get(1).get("Idempotency-Key"));assertThat(status(s)).isEqualTo("failure");assertThat(owner.queryForObject("SELECT attempts FROM public.bot_http_calls WHERE flow_id=?",Integer.class,s.flow())).isEqualTo(2);worker.processOne();assertThat(http.requests).hasSize(2);
 }
 @Test void interruptedTransmittedAttemptBecomesUncertainWithoutReplay()throws Exception{
  var s=active(List.of(coupon()),true,"Coupon {{flow.coupon}}");inbound(s,"wamid."+UUID.randomUUID());owner.update("UPDATE public.bot_http_calls SET status='sending',attempts=1,started_at=now()-interval '3 minutes',updated_at=now()-interval '3 minutes' WHERE flow_id=?",s.flow());worker.processOne();BotRuntimeIT.drain();assertThat(status(s)).isEqualTo("uncertain");assertThat(http.requests).isEmpty();assertThat(fake.sent.getLast()).endsWith(":HTTP failed");
 }
 @Test void invalidTypedMappingRollsBackAllCustomFieldWrites()throws Exception{
  String suffix=UUID.randomUUID().toString().replace("-","").substring(0,8),text="http_text_"+suffix,number="http_num_"+suffix;
  assertThat(req(BotRuntimeIT.member,"POST",ContactMediaIT.F,ContactMediaIT.field(text,"text",List.of())).statusCode()).isEqualTo(201);assertThat(req(BotRuntimeIT.member,"POST",ContactMediaIT.F,ContactMediaIT.field(number,"number",List.of())).statusCode()).isEqualTo(201);
  var s=active(List.of(Map.of("path","coupon.code","target","custom","name",text),Map.of("path","coupon.code","target","custom","name",number)),false,"HTTP succeeded");
  var contact=req(BotRuntimeIT.member,"POST",ContactMediaIT.C,Map.of("phone",s.phone(),"firstName","Sam","lastName","Example","email","","country","","values",Map.of(text,"original",number,"123")));assertThat(contact.statusCode()).as(contact.body()).isEqualTo(201);String id=json.readTree(contact.body()).path("id").asString();inbound(s,"wamid."+UUID.randomUUID());worker.processOne();BotRuntimeIT.drain();assertThat(status(s)).isEqualTo("failure");var saved=json.readTree(req(BotRuntimeIT.member,"GET",ContactMediaIT.C+"/"+id,null).body());assertThat(saved.path("values").path(text).asString()).isEqualTo("original");assertThat(saved.path("values").path(number).asString()).isEqualTo("123");assertThat(fake.sent.getLast()).endsWith(":HTTP failed");
 }
 @Test void deletedContactCannotSilentlySucceedOrPersistPartialMappings()throws Exception{
  String key="http_missing_"+UUID.randomUUID().toString().replace("-","").substring(0,8);assertThat(req(BotRuntimeIT.member,"POST",ContactMediaIT.F,ContactMediaIT.field(key,"text",List.of())).statusCode()).isEqualTo(201);
  var s=active(List.of(coupon(),Map.of("path","coupon.code","target","custom","name",key)),false,"Coupon {{flow.coupon}}");var contact=req(BotRuntimeIT.member,"POST",ContactMediaIT.C,Map.of("phone",s.phone(),"firstName","Removed","lastName","Example","email","","country","","values",Map.of(key,"original")));assertThat(contact.statusCode()).as(contact.body()).isEqualTo(201);UUID id=UUID.fromString(json.readTree(contact.body()).path("id").asString());
  inbound(s,"wamid."+UUID.randomUUID());assertThat(status(s)).isEqualTo("pending");owner.update("DELETE FROM public.contacts WHERE id=?",id);assertThat(worker.processOne()).isTrue();BotRuntimeIT.drain();assertThat(status(s)).isEqualTo("failure");assertThat(fake.sent.getLast()).endsWith(":HTTP failed");assertThat(owner.queryForObject("SELECT variables::text FROM public.bot_runs WHERE flow_id=?",String.class,s.flow())).doesNotContain("SAVE20","flow.coupon");assertThat(owner.queryForObject("SELECT count(*) FROM public.contact_custom_values WHERE contact_id=?",Integer.class,id)).isZero();
 }
 @Test void explicitTestOnlyReturnsPreviewAndNeverExecutesSuccessorsOrWritesContact()throws Exception{
  var member=BotRuntimeIT.member;String key="http_test_"+UUID.randomUUID().toString().replace("-","").substring(0,8);assertThat(req(member,"POST",ContactMediaIT.F,ContactMediaIT.field(key,"text",List.of())).statusCode()).isEqualTo(201);
  var ch=create(member);var bot=ChannelBotsIT.bot(member,ch);String path=ChannelBotsIT.F+"/"+bot.path("id").asString();var cfg=HttpApiIT.config();cfg.put("mappings",List.of(Map.of("path","coupon.code","target","custom","name",key)));assertThat(req(member,"PUT",path,HttpApiIT.graph(ch,0,cfg)).statusCode()).isEqualTo(200);
  var contact=req(member,"POST",ContactMediaIT.C,Map.of("phone","92300"+Long.toString(Math.abs(UUID.randomUUID().getLeastSignificantBits()%10000000L)+10000000L),"firstName","Pat","lastName","Example","email","","country","","values",Map.of(key,"original")));String contactId=json.readTree(contact.body()).path("id").asString();
  var call=req(member,"POST",path+"/http/test",Map.of("nodeKey","http","expectedRevision",1,"config",cfg,"contactId",contactId,"variables",Map.of()));assertThat(call.statusCode()).as(call.body()).isEqualTo(201);String callId=json.readTree(call.body()).path("id").asString();assertThat(worker.processOne()).isTrue();BotRuntimeIT.drain();assertThat(fake.sent).isEmpty();assertThat(json.readTree(req(member,"GET",ContactMediaIT.C+"/"+contactId,null).body()).path("values").path(key).asString()).isEqualTo("original");var result=req(member,"GET",path+"/http/calls/"+callId,null);assertThat(result.statusCode()).isEqualTo(200);assertThat(result.body()).contains("SAVE20");assertThat(result.headers().firstValue("Cache-Control").orElse("")).contains("no-store");assertThat(req(member,"GET",path+"/http/calls",null).body()).doesNotContain("SAVE20");owner.update("UPDATE public.bot_http_calls SET preview_until=now()-interval '1 second' WHERE id=?",UUID.fromString(callId));assertThat(req(member,"GET",path+"/http/calls/"+callId,null).body()).doesNotContain("SAVE20");
 }
}

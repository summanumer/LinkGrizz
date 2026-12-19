package com.whatsappconnect.database;
import java.util.*;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.*;
import tools.jackson.databind.JsonNode;
import static com.whatsappconnect.database.ChannelApiIT.*;
import static org.assertj.core.api.Assertions.*;
class HttpApiIT {
 @BeforeAll static void boot()throws Exception{ChannelApiIT.start();}
 @AfterAll static void close()throws Exception{ChannelApiIT.stop();}
 @BeforeEach void reset(){http.reset();}
 static Map<String,Object> config(){var cfg=new LinkedHashMap<String,Object>();cfg.put("method","POST");cfg.put("url","https://example.com/webhook?key=private-value");cfg.put("headers",List.of(Map.of("name","Authorization","value","Bearer private-header")));cfg.put("bodyType","contact");cfg.put("body","{}");cfg.put("retry",false);cfg.put("mappings",List.of());cfg.put("successNodeKey","end");cfg.put("failureNodeKey","end");return cfg;}
 static Map<String,Object> graph(JsonNode ch,long revision,Object cfg){var graph=new HashMap<>(ChannelBotsIT.graph(ch,revision,""));graph.put("nodes",List.of(Map.of("key","start","type","start","text","","nextNodeKey","http","x",0,"y",0),Map.of("key","http","type","http_request","text","","nextNodeKey","","x",400,"y",0,"httpRequest",cfg),Map.of("key","end","type","end","text","","nextNodeKey","","x",800,"y",0)));return graph;}
 @Test void rejectsTestForGhostNodeBeforeCreatingQueueWork()throws Exception{
  var b=browser();var ch=create(b);var bot=ChannelBotsIT.bot(b,ch);UUID flow=UUID.fromString(bot.path("id").asString());String path=ChannelBotsIT.F+"/"+flow;var cfg=config();assertThat(req(b,"PUT",path,graph(ch,0,cfg)).statusCode()).isEqualTo(200);
  var response=req(b,"POST",path+"/http/test",Map.of("nodeKey","ghost","expectedRevision",1,"config",cfg,"variables",Map.of()));assertThat(response.statusCode()).as(response.body()).isEqualTo(400);assertThat(owner.queryForObject("SELECT count(*) FROM public.bot_http_calls WHERE flow_id=?",Integer.class,flow)).isZero();assertThat(http.requests).isEmpty();
 }
 @Test void nullHttpEdgesReturnValidationErrorWithoutServerFailure()throws Exception{
  var b=browser();var ch=create(b);var bot=ChannelBotsIT.bot(b,ch);String path=ChannelBotsIT.F+"/"+bot.path("id").asString();var cfg=config();cfg.put("successNodeKey",null);cfg.put("failureNodeKey",null);var saved=req(b,"PUT",path,graph(ch,0,cfg));assertThat(saved.statusCode()).as(saved.body()).isIn(200,400);if(saved.statusCode()==200){var activated=req(b,"POST",path+"/activate",Map.of("expectedRevision",1));assertThat(activated.statusCode()).as(activated.body()).isEqualTo(400);}assertThat(http.requests).isEmpty();
 }
 @Test void ownedTestCallAndMaskedConfigRoundTripWithoutCrossNodeRebinding()throws Exception{
  var b=browser();var ch=create(b);var bot=ChannelBotsIT.bot(b,ch);String root=ChannelBotsIT.F+"/"+bot.path("id").asString();var cfg=config();
  var saved=req(b,"PUT",root,graph(ch,0,cfg));assertThat(saved.statusCode()).as(saved.body()).isEqualTo(200);assertThat(saved.body()).doesNotContain("private-header","private-value");assertThat(saved.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
  var revealed=req(b,"POST",root+"/http/reveal",Map.of("nodeKey","http","expectedRevision",1));assertThat(revealed.statusCode()).as(revealed.body()).isEqualTo(200);assertThat(revealed.body()).contains("private-header","private-value");assertThat(revealed.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
  var masked=json.readTree(saved.body()).path("nodes");JsonNode protectedConfig=null;for(var node:masked)if(node.path("key").asString().equals("http"))protectedConfig=node.path("httpRequest");assertThat(protectedConfig).isNotNull();
  var roundtrip=req(b,"PUT",root,graph(ch,1,protectedConfig));assertThat(roundtrip.statusCode()).as(roundtrip.body()).isEqualTo(200);assertThat(roundtrip.body()).doesNotContain("private-header","private-value");
  var another=ChannelBotsIT.bot(b,ch);assertThat(req(b,"PUT",ChannelBotsIT.F+"/"+another.path("id").asString(),graph(ch,0,protectedConfig)).statusCode()).isEqualTo(400);
  var call=req(b,"POST",root+"/http/test",Map.of("nodeKey","http","expectedRevision",2,"config",cfg,"variables",Map.of()));assertThat(call.statusCode()).as(call.body()).isEqualTo(201);assertThat(call.body()).doesNotContain("private-header","private-value");
  assertThat(http.requests).isEmpty();var other=browser();assertThat(req(other,"GET",root+"/http/calls",null).statusCode()).isEqualTo(404);
  assertThat(request(b.client(),"POST",root+"/http/test",Map.of("nodeKey","http","expectedRevision",2,"config",cfg),false,"http://127.0.0.1:3001").statusCode()).isEqualTo(403);
 }
 @Test void signingKeysAreOwnerManagedEncryptedAndAllowOneGracePeriod()throws Exception{
  var b=browser();String p="/api/workspace/http-signing";var initial=req(b,"GET",p,null);assertThat(initial.statusCode()).isEqualTo(200);assertThat(json.readTree(initial.body()).path("hasSecret").asBoolean()).isFalse();
  var created=req(b,"POST",p+"/rotate",Map.of());assertThat(created.statusCode()).as(created.body()).isEqualTo(200);assertThat(json.readTree(created.body()).path("previousUntil").isNull()).isTrue();
  var reveal=req(b,"POST",p+"/reveal",Map.of());assertThat(reveal.statusCode()).isEqualTo(200);String secret=json.readTree(reveal.body()).path("secret").asString();assertThat(secret).startsWith("whsec_");assertThat(reveal.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
  UUID account=owner.queryForObject("SELECT account_id FROM public.profiles WHERE user_id=?",UUID.class,b.user());assertThat(owner.queryForObject("SELECT current_secret FROM public.bot_http_signing_keys WHERE account_id=?",String.class,account)).startsWith("gcm1:").doesNotContain(secret);
  assertThat(req(b,"POST",p+"/rotate",Map.of()).statusCode()).isEqualTo(200);var signing=app.getBean(com.whatsappconnect.flows.http.HttpKeys.class).headers(account,UUID.randomUUID(),new byte[0]);assertThat(signing.get("X-WhatsApp-Connect-Signature").split("v1=",-1)).hasSize(3);assertThat(req(b,"POST",p+"/rotate",Map.of()).statusCode()).isEqualTo(409);assertThat(req(b,"GET",p,null).body()).doesNotContain(secret,"whsec_");
  owner.update("UPDATE public.profiles SET account_role='agent' WHERE user_id=?",b.user());var agent=req(b,"GET",p,null);assertThat(agent.statusCode()).isEqualTo(200);assertThat(json.readTree(agent.body()).path("canManage").asBoolean()).isFalse();assertThat(req(b,"POST",p+"/reveal",Map.of()).statusCode()).isEqualTo(403);assertThat(req(b,"POST",p+"/rotate",Map.of()).statusCode()).isEqualTo(403);
  owner.update("UPDATE public.profiles SET account_role='viewer' WHERE user_id=?",b.user());assertThat(req(b,"GET",p,null).statusCode()).isEqualTo(403);
 }
 @Test void contactPickerTraversesBeyondOneHundredWithoutCrossWorkspaceOrWildcardSearch()throws Exception{
  var b=browser();UUID account=owner.queryForObject("SELECT account_id FROM public.profiles WHERE user_id=?",UUID.class,b.user());
  for(int i=0;i<121;i++)owner.update("INSERT INTO public.contacts(id,user_id,account_id,phone,name,first_name,last_name) VALUES(?,?,?,?,?,?,?)",UUID.randomUUID(),b.user(),account,"92300"+String.format("%07d",i),i==0?"Literal%_name":"Person "+i,"Person",Integer.toString(i));
  var ids=new HashSet<String>();String cursor="";int pages=0;do{var response=req(b,"GET","/api/workspace/http-contacts?cursor="+cursor,null);assertThat(response.statusCode()).as(response.body()).isEqualTo(200);var page=json.readTree(response.body());assertThat(page.path("contacts").size()).isLessThanOrEqualTo(50);for(var contact:page.path("contacts"))assertThat(ids.add(contact.path("id").asString())).isTrue();cursor=page.path("nextCursor").asString("");pages++;assertThat(pages).isLessThan(5);}while(!cursor.isEmpty());assertThat(ids).hasSize(121);assertThat(pages).isEqualTo(3);
  var literal=req(b,"GET","/api/workspace/http-contacts?q="+URLEncoder.encode("%_",StandardCharsets.UTF_8),null);assertThat(json.readTree(literal.body()).path("contacts").size()).isEqualTo(1);assertThat(json.readTree(req(browser(),"GET","/api/workspace/http-contacts",null).body()).path("contacts").size()).isZero();assertThat(req(b,"GET","/api/workspace/http-contacts?cursor=invalid",null).statusCode()).isEqualTo(400);
 }
}

package com.whatsappconnect.database;

import java.util.*;
import org.junit.jupiter.api.*;
import static com.whatsappconnect.database.ChannelApiIT.*;
import static org.assertj.core.api.Assertions.*;

class ContactMediaIT {
 @BeforeAll static void boot() throws Exception {ChannelApiIT.start();}
 @AfterAll static void close() throws Exception {ChannelApiIT.stop();}
 static final String F="/api/workspace/contact-fields",C="/api/workspace/contacts";
 static Map<String,Object> field(String key,String type,List<String> options){return Map.of("name","Order number","key",key,"type",type,"description","Reference","options",options);}
 static java.net.http.HttpResponse<String> upload(Browser b,String type,String name,byte[] data)throws Exception{
  var csrf=json.readTree(request(b.client(),"GET","/api/auth/csrf",null,false,null).body());String boundary="fixture-upload";
  byte[] head=("--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\""+name+"\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8),tail=("\r\n--"+boundary+"--\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
  var body=java.net.http.HttpRequest.BodyPublishers.concat(java.net.http.HttpRequest.BodyPublishers.ofByteArray(head),java.net.http.HttpRequest.BodyPublishers.ofByteArray(data),java.net.http.HttpRequest.BodyPublishers.ofByteArray(tail));
  var request=java.net.http.HttpRequest.newBuilder(java.net.URI.create(base+"/api/workspace/media?type="+type)).header("Origin","http://127.0.0.1:3001").header(csrf.path("headerName").asString(),csrf.path("token").asString()).header("Content-Type","multipart/form-data; boundary="+boundary).POST(body).build();return b.client().send(request,java.net.http.HttpResponse.BodyHandlers.ofString());
 }
 @Test void privateUploadsRejectWrongContentAndCrossWorkspaceReads()throws Exception{
  var a=browser();byte[] png=Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aVxQAAAAASUVORK5CYII=");var response=upload(a,"image","fixture.png",png);assertThat(response.statusCode()).as(response.body()).isEqualTo(201);var asset=json.readTree(response.body());String content="/api/workspace/media/"+asset.path("id").asString()+"/content";assertThat(req(a,"GET",content,null).statusCode()).isEqualTo(200);assertThat(req(browser(),"GET",content,null).statusCode()).isEqualTo(404);assertThat(upload(a,"document","fake.pdf",png).statusCode()).isEqualTo(400);assertThat(upload(a,"image","huge.png",new byte[5*1024*1024+1]).statusCode()).isEqualTo(413);
 }
 @Test void galleryCanReachAssetsBeyondTheFirstHundred()throws Exception{
  var a=browser();UUID account=owner.queryForObject("SELECT account_id FROM public.profiles WHERE user_id=?",UUID.class,a.user());owner.update("INSERT INTO public.automation_media(account_id,user_id,filename,media_type,mime_type,byte_size) SELECT ?,?,'image-'||n||'.png','image','image/png',8 FROM generate_series(1,101) n",account,a.user());var ids=new HashSet<String>();String cursor="";int pages=0;do{var response=req(a,"GET","/api/workspace/media?type=image&cursor="+java.net.URLEncoder.encode(cursor,java.nio.charset.StandardCharsets.UTF_8),null);assertThat(response.statusCode()).isEqualTo(200);var page=json.readTree(response.body());page.path("assets").forEach(asset->assertThat(ids.add(asset.path("id").asString())).isTrue());cursor=page.path("nextCursor").asString("");pages++;}while(!cursor.isEmpty()&&pages<5);assertThat(ids).hasSize(101);assertThat(pages).isEqualTo(3);
 }
 @Test void createsTypedFieldsAndStoresDifferentValuesPerContact() throws Exception {
  var a=browser();assertThat(req(a,"POST",F,field("order_number","number",List.of())).statusCode()).isEqualTo(201);
  assertThat(req(a,"POST",F,field("order_number","text",List.of())).statusCode()).isEqualTo(409);
  assertThat(req(a,"POST",F,field("due_date","date",List.of())).statusCode()).isEqualTo(201);
  assertThat(req(a,"POST",F,field("plan","dropdown",List.of("Basic","Pro"))).statusCode()).isEqualTo(201);
  var input=new HashMap<String,Object>(Map.of("phone","+92 300 1234567","firstName","Sam","lastName","Lee","email","sam@example.com","country","Pakistan","values",Map.of("order_number","123","due_date","2026-12-01","plan","Pro")));
  var saved=req(a,"POST",C,input);assertThat(saved.statusCode()).as(saved.body()).isEqualTo(201);var contact=json.readTree(saved.body());assertThat(contact.path("values").path("order_number").asString()).isEqualTo("123");
  var second=new HashMap<>(input);second.put("phone","923009999999");second.put("values",Map.of("order_number","456"));assertThat(req(a,"POST",C,second).statusCode()).isEqualTo(201);assertThat(json.readTree(req(a,"GET",C+"/"+contact.path("id").asString(),null).body()).path("values").path("order_number").asString()).isEqualTo("123");
  input.put("values",Map.of("due_date","2026-02-30"));assertThat(req(a,"PUT",C+"/"+contact.path("id").asString(),input).statusCode()).isEqualTo(400);
  input.put("values",Map.of("plan","Unknown"));assertThat(req(a,"PUT",C+"/"+contact.path("id").asString(),input).statusCode()).isEqualTo(400);
  var b=browser();assertThat(req(b,"GET",C+"/"+contact.path("id").asString(),null).statusCode()).isEqualTo(404);assertThat(json.readTree(req(b,"GET",F,null).body()).path("fields").size()).isZero();
  owner.update("UPDATE public.profiles SET account_role='agent' WHERE user_id=?",a.user());assertThat(req(a,"POST",F,field("blocked","text",List.of())).statusCode()).isEqualTo(403);
  owner.update("UPDATE public.profiles SET account_role='viewer' WHERE user_id=?",a.user());assertThat(req(a,"POST",C,input).statusCode()).isEqualTo(403);
 }
}

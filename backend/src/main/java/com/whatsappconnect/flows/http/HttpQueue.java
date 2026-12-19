package com.whatsappconnect.flows.http;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;
import com.whatsappconnect.flows.FlowGraph;
import com.whatsappconnect.integrations.meta.CredentialCipher;
/** Encrypted immutable context shared by the test API and unattended worker. */
public final class HttpQueue {
 private HttpQueue(){}
 public record Snapshot(HttpConfig config,Map<String,String> variables,Map<String,String> values,Map<String,Object> contact,HttpTransport.Request request){}
 public static String purpose(UUID id){return "http-call:"+id;}
 public static String encrypt(JsonMapper json,CredentialCipher cipher,UUID account,UUID id,Snapshot value){return cipher.encryptWorkspace(account,purpose(id),json.writeValueAsString(value));}
 public static Snapshot decrypt(JsonMapper json,CredentialCipher cipher,UUID account,UUID id,String value){return json.readValue(cipher.decryptWorkspace(account,purpose(id),value),Snapshot.class);}
 public static void enqueue(JdbcTemplate db,JsonMapper json,CredentialCipher cipher,UUID account,UUID channel,UUID flow,long revision,UUID run,UUID inbound,String recipient,Instant time,FlowGraph.Node node,Map<String,String> variables,Map<String,String> contactValues){
  UUID id=UUID.randomUUID();var values=new HashMap<>(contactValues);values.putAll(variables);var body=contact(db,account,recipient,contactValues,variables);var snapshot=new Snapshot(node.httpRequest(),new HashMap<>(variables),values,body,null);
  db.update("INSERT INTO public.bot_http_calls(id,account_id,flow_id,flow_revision,node_key,run_id,channel_id,inbound_id,recipient,method,address,snapshot,mappings) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?::jsonb)",id,account,flow,revision,node.key(),run,channel,inbound,recipient,node.httpRequest().method(),address(node.httpRequest().url()),encrypt(json,cipher,account,id,snapshot),json.writeValueAsString(node.httpRequest().mappings()));
 }
 public static String address(String raw){try{var uri=java.net.URI.create(raw);if(uri.getHost()==null)return "Dynamic address";return "https://"+uri.getHost()+(uri.getPort()<0?"":":"+uri.getPort())+Objects.toString(uri.getRawPath(),"");}catch(Exception e){return "Dynamic address";}}
 public static Map<String,Object> contact(JdbcTemplate db,UUID account,String phone,Map<String,String> values,Map<String,String> variables){
  var body=new LinkedHashMap<String,Object>();body.put("name",values.getOrDefault("contact.full_name",""));for(var key:List.of("first_name","last_name","email","phone","country"))body.put(key,values.getOrDefault("contact."+key,""));body.put("opt_in",null);
  var custom=new LinkedHashMap<String,String>();values.forEach((key,value)->{if(key.startsWith("custom."))custom.put(key.substring(7),value);});body.put("custom_fields",custom);
  var answers=new LinkedHashMap<String,String>();variables.forEach((key,value)->answers.put(key.startsWith("flow.")?key.substring(5):key,value));body.put("answers",answers);
  var ids=db.queryForList("SELECT id FROM public.contacts WHERE account_id=? AND phone_normalized=?",UUID.class,account,phone);body.put("id",ids.isEmpty()?null:ids.getFirst().toString());
  body.put("labels",ids.isEmpty()?List.of():db.queryForList("SELECT t.name FROM public.contact_tags ct JOIN public.tags t ON t.id=ct.tag_id AND t.account_id=? JOIN public.contacts c ON c.id=ct.contact_id AND c.account_id=? WHERE c.id=? ORDER BY t.name,t.id",String.class,account,account,ids.getFirst()));return body;
 }
 public static Map<String,Object> pretend(Map<String,String> values,Map<String,String> variables){var body=new LinkedHashMap<String,Object>();body.put("id",null);body.put("name","Alex Example");body.put("first_name","Alex");body.put("last_name","Example");body.put("phone","15555550123");body.put("email","alex@example.invalid");body.put("country","US");body.put("opt_in",null);body.put("labels",List.of());body.put("custom_fields",Map.of());var answers=new HashMap<String,String>();variables.forEach((key,value)->answers.put(key.startsWith("flow.")?key.substring(5):key,value));body.put("answers",answers);for(var key:List.of("first_name","last_name","email","phone","country"))values.put("contact."+key,body.get(key).toString());values.put("contact.full_name","Alex Example");return body;}
}
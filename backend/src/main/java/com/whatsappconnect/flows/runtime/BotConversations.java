package com.whatsappconnect.flows.runtime;

import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import com.whatsappconnect.flows.*;
import com.whatsappconnect.contacts.*;

/** Runs inside BotWorker's receipt transaction and recipient advisory lock. No provider I/O. */
public final class BotConversations {
 public static final class AwaitingAcceptance extends RuntimeException {}
 private final ButtonPrompts prompts;
 private final com.whatsappconnect.flows.http.HttpConfigVault vault;private final com.whatsappconnect.integrations.meta.CredentialCipher cipher;
 private final JdbcTemplate db;private final JsonMapper json;
 public BotConversations(JdbcTemplate db,JsonMapper json,com.whatsappconnect.integrations.meta.CredentialCipher cipher){this.db=db;this.json=json;this.cipher=cipher;this.vault=new com.whatsappconnect.flows.http.HttpConfigVault(cipher);prompts=new ButtonPrompts(db,json);}
 private record Run(UUID id,UUID flow,long revision,String node,String status,Map<String,String> values,Instant since,String provider){}
 public List<FlowGraph.Node> nodes(UUID account,UUID flow){return db.query("SELECT n.* FROM public.flow_nodes n JOIN public.flows f ON f.id=n.flow_id WHERE f.account_id=? AND f.id=?",(r,n)->{var cfg=json.readTree(r.getString("config"));return new FlowGraph.Node(r.getString("node_key"),r.getString("node_type"),cfg.path("text").asString(""),cfg.path("next_node_key").asString(""),0,0,cfg.hasNonNull("media")?json.treeToValue(cfg.get("media"),FlowGraph.Media.class):null,cfg.hasNonNull("link_button")?json.treeToValue(cfg.get("link_button"),FlowGraph.LinkButton.class):null,cfg.hasNonNull("question")?json.treeToValue(cfg.get("question"),FlowGraph.Question.class):null,cfg.hasNonNull("buttons")?json.treeToValue(cfg.get("buttons"),FlowGraph.Buttons.class):null,cfg.hasNonNull("http_request")?vault.open(account,flow,r.getString("node_key"),json.treeToValue(cfg.get("http_request"),com.whatsappconnect.flows.http.HttpConfig.class)):null);},account,flow);}
 public void cleanup(){prompts.cleanup();db.update("UPDATE public.bot_runs r SET status='cancelled',updated_at=clock_timestamp() WHERE r.status IN ('running','asking','waiting') AND (r.expires_at<now() OR NOT EXISTS(SELECT 1 FROM public.flows f JOIN public.flow_channels fc ON fc.account_id=f.account_id AND fc.flow_id=f.id JOIN public.channels c ON c.account_id=fc.account_id AND c.id=fc.channel_id WHERE f.account_id=r.account_id AND f.id=r.flow_id AND f.status='active' AND f.revision=r.flow_revision AND c.id=r.channel_id AND c.enabled))");}
 public void supersede(UUID account,UUID channel,String sender){prompts.cancel(account,channel,sender);}
 public void start(UUID account,UUID channel,UUID flow,long revision,UUID inbound,String sender,Instant time,List<FlowGraph.Node> nodes,Map<String,String> contact){
  prompts.cancel(account,channel,sender);String first=nodes.stream().filter(n->n.type().equals("start")).findFirst().orElseThrow().nextNodeKey();startAt(account,channel,flow,revision,inbound,sender,time,nodes,first,new HashMap<>(),contact);
 }
 private void startAt(UUID account,UUID channel,UUID flow,long revision,UUID inbound,String sender,Instant time,List<FlowGraph.Node> nodes,String first,Map<String,String> variables,Map<String,String> contact){
  UUID id=UUID.randomUUID();db.update("INSERT INTO public.bot_runs(id,account_id,channel_id,flow_id,flow_revision,recipient,node_key,status,expires_at) VALUES(?,?,?,?,?,?,?,'running',?)",id,account,channel,flow,revision,sender,first,java.sql.Timestamp.from(time.plus(Duration.ofHours(24))));
  advance(account,channel,flow,revision,id,inbound,sender,time,nodes,first,variables,contact);
 }
 public boolean resume(UUID account,UUID channel,UUID inbound,String sender,Instant time,Instant received,JsonNode message,Map<String,String> contact){
  if(message.path("type").asString("").equals("interactive")&&message.path("interactive").path("type").asString("").equals("button_reply")){
   var selected=prompts.select(account,channel,sender,time,received,message);
   if(selected!=null){var graph=nodes(account,selected.flow());var source=graph.stream().filter(n->n.key().equals(selected.node())&&n.buttons()!=null).findFirst().orElse(null);if(source==null)return true;var choice=source.buttons().choices().stream().filter(b->b.id().equals(selected.button())).findFirst().orElse(null);if(choice==null)return true;
    prompts.consume(account,selected.id());db.update("UPDATE public.bot_runs SET status='cancelled',updated_at=clock_timestamp() WHERE account_id=? AND channel_id=? AND recipient=? AND status IN ('running','asking','waiting')",account,channel,sender);db.update("UPDATE public.bot_deliveries SET status='skipped',last_error='A reply button selected another path.',updated_at=clock_timestamp() WHERE account_id=? AND channel_id=? AND recipient=? AND status='pending' AND run_id IN (SELECT id FROM public.bot_runs WHERE account_id=? AND status='cancelled')",account,channel,sender,account);prompts.cancel(account,channel,sender);startAt(account,channel,selected.flow(),selected.revision(),inbound,sender,time,graph,choice.nextNodeKey(),selected.variables(),contact);return true;
   }if(prompts.inFlight(account,channel,sender))throw new AwaitingAcceptance();return true;
  }
  var rows=db.query("SELECT * FROM public.bot_runs WHERE account_id=? AND channel_id=? AND recipient=? AND status IN ('running','asking','waiting') FOR UPDATE",(r,n)->{var vars=new HashMap<String,String>();json.readTree(r.getString("variables")).properties().forEach(e->vars.put(e.getKey(),e.getValue().asString()));return new Run(r.getObject("id",UUID.class),r.getObject("flow_id",UUID.class),r.getLong("flow_revision"),r.getString("node_key"),r.getString("status"),vars,r.getTimestamp("waiting_since")==null?null:r.getTimestamp("waiting_since").toInstant(),r.getString("prompt_provider_id"));},account,channel,sender);
  if(rows.isEmpty())return false;var run=rows.getFirst();if(!run.status().equals("waiting")){if(run.status().equals("asking")&&Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM public.bot_deliveries WHERE account_id=? AND run_id=? AND status='sending')",Boolean.class,account,run.id())))throw new AwaitingAcceptance();return true;}
  if(received.isBefore(run.since())||time.isBefore(run.since().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)))return true;
  String context=message.path("context").path("id").asString("");if(!context.isEmpty()&&!context.equals(run.provider()))return true;
  var nodes=nodes(account,run.flow());var node=nodes.stream().filter(n->n.key().equals(run.node())).findFirst().orElseThrow();if(node.type().equals("ask_buttons")){prompts.cancel(account,channel,sender);advance(account,channel,run.flow(),run.revision(),run.id(),inbound,sender,time,nodes,node.nextNodeKey(),run.values(),contact);return true;}var q=node.question();String raw="";
  if(message.path("type").asString("").equals("text"))raw=message.path("text").path("body").asString("");
  else if(q.expected().equals("choice")&&context.equals(run.provider())){String option=message.path("interactive").path("list_reply").path("id").asString("");try{if(option.matches("option_[0-9]"))raw=q.options().get(Integer.parseInt(option.substring(7)));}catch(IndexOutOfBoundsException ignored){}}
  boolean skip=q.allowSkip()&&raw.strip().equalsIgnoreCase("skip");String answer;
  try{answer=skip?"":QuestionRules.answer(q.expected(),raw,q.options());if(!skip)saveCustom(account,sender,q,answer);}
  catch(IllegalArgumentException e){var values=new HashMap<>(contact);values.putAll(run.values());String reply;try{reply=ContactVariables.render(q.invalidReply(),values,1024);if(reply.isBlank())throw new com.whatsappconnect.shared.WorkspaceFeatureFailure(400,"Empty invalid reply");}catch(com.whatsappconnect.shared.WorkspaceFeatureFailure invalid){fail(account,run.id());queue(account,channel,run.flow(),run.revision(),run.id(),inbound,sender,time,List.of(new ReplyAction("text","",null,null,null,null)));db.update("UPDATE public.bot_deliveries SET status='failed',last_error='Invalid-answer reply is empty or too long after inserting values.' WHERE account_id=? AND inbound_id=?",account,inbound);return true;}queue(account,channel,run.flow(),run.revision(),run.id(),inbound,sender,time,List.of(new ReplyAction("text",reply,null,null,null,null)));return true;}
  var values=run.values();values.put("flow."+q.variable(),answer);contact=InboundContactValues.snapshot(db,account,sender,"");
  advance(account,channel,run.flow(),run.revision(),run.id(),inbound,sender,time,nodes,node.nextNodeKey(),values,contact);return true;
 }
 private void saveCustom(UUID account,String sender,FlowGraph.Question q,String answer){
  if(q.customField()==null||q.customField().isBlank())return;
  var rows=db.query("SELECT id,field_type,field_options::text FROM public.custom_fields WHERE account_id=? AND field_key=?",(r,n)->{var options=new ArrayList<String>();if(r.getString(3)!=null)json.readTree(r.getString(3)).forEach(v->options.add(v.asString()));if(!QuestionRules.compatible(r.getString(2),options,q))throw new IllegalArgumentException("Custom field changed");return r.getObject(1,UUID.class);},account,q.customField());if(rows.size()!=1)throw new IllegalArgumentException("Missing custom field");
  db.update("INSERT INTO public.contact_custom_values(account_id,contact_id,custom_field_id,value) SELECT ?,id,?,? FROM public.contacts WHERE account_id=? AND phone_normalized=? ON CONFLICT(contact_id,custom_field_id) DO UPDATE SET value=EXCLUDED.value",account,rows.getFirst(),answer,account,sender);
 }
 public void advance(UUID account,UUID channel,UUID flow,long revision,UUID run,UUID inbound,String sender,Instant time,List<FlowGraph.Node> nodes,String cursor,Map<String,String> variables,Map<String,String> contact){
  var byKey=new HashMap<String,FlowGraph.Node>();nodes.forEach(n->byKey.put(n.key(),n));var values=new HashMap<>(contact);values.putAll(variables);var actions=new ArrayList<ReplyAction>();String state="running",key=cursor;
  try{var seen=new HashSet<String>();while(true){if(!seen.add(key))throw new IllegalArgumentException("Loop");var node=Objects.requireNonNull(byKey.get(key));if(node.type().equals("end")){key="";break;}
    if(node.type().equals("http_request")){com.whatsappconnect.flows.http.HttpQueue.enqueue(db,json,cipher,account,channel,flow,revision,run,inbound,sender,time,node,variables,contact);state="running";break;}
    var action=ReplyAction.resolve(node,values);if(node.type().equals("ask_buttons"))action=action.withPrompt(prompts.create(account,channel,flow,revision,run,sender,node.key(),variables,time));actions.add(action);if(node.type().equals("ask_question")||node.type().equals("ask_buttons")&&!node.buttons().carryOn()){state="asking";break;}key=node.nextNodeKey();}
   if(actions.isEmpty()&&key.isEmpty())state="completed";
   db.update("UPDATE public.bot_runs SET node_key=?,variables=?::jsonb,status=?,waiting_since=NULL,prompt_provider_id=NULL,expires_at=?,updated_at=clock_timestamp() WHERE account_id=? AND id=?",key,json.writeValueAsString(variables),state,java.sql.Timestamp.from(time.plus(Duration.ofHours(24))),account,run);
   if(!actions.isEmpty())queue(account,channel,flow,revision,run,inbound,sender,time,actions);
  }catch(com.whatsappconnect.shared.WorkspaceFeatureFailure|IllegalArgumentException|NullPointerException e){fail(account,run);queue(account,channel,flow,revision,run,inbound,sender,time,List.of(new ReplyAction("text","",null,null,null,null)));db.update("UPDATE public.bot_deliveries SET status='failed',last_error='A question value is missing or invalid. Review the bot and contact.' WHERE account_id=? AND inbound_id=?",account,inbound);}
 }
 private void queue(UUID account,UUID channel,UUID flow,long revision,UUID run,UUID inbound,String sender,Instant time,List<ReplyAction> actions){db.update("INSERT INTO public.bot_deliveries(account_id,channel_id,flow_id,flow_revision,run_id,inbound_id,recipient,message_at,messages,segment_key) VALUES(?,?,?,?,?,?,?,?,?::jsonb,?)",account,channel,flow,revision,run,inbound,sender,java.sql.Timestamp.from(time),json.writeValueAsString(actions),UUID.randomUUID().toString());}
 public void buttonClaimed(UUID account,UUID run,ReplyAction action){prompts.claimed(account,action.buttons().promptId());if(!action.buttons().carryOn())db.update("UPDATE public.bot_runs SET waiting_since=clock_timestamp() WHERE account_id=? AND id=? AND status='asking'",account,run);}
 public void buttonAccepted(UUID account,UUID run,ReplyAction action,String provider,boolean last){prompts.accepted(account,action.buttons().promptId(),provider);accepted(account,run,action.buttons().carryOn()?"text":"question",provider,last);}
 public void fail(UUID account,UUID run){db.update("UPDATE public.bot_runs SET status='failed',updated_at=clock_timestamp() WHERE account_id=? AND id=? AND status IN ('running','asking','waiting')",account,run);}
 /** Called in the same transaction as the durable acceptance cursor update. */
 public void accepted(UUID account,UUID run,String type,String provider,boolean last){if(run==null)return;if(type.equals("question"))db.update("UPDATE public.bot_runs SET status='waiting',waiting_since=coalesce(waiting_since,clock_timestamp()),prompt_provider_id=?,updated_at=clock_timestamp() WHERE account_id=? AND id=? AND status='asking'",provider,account,run);else if(last)db.update("UPDATE public.bot_runs SET status='completed',updated_at=clock_timestamp() WHERE account_id=? AND id=? AND status='running' AND node_key='' AND NOT EXISTS(SELECT 1 FROM public.bot_deliveries d WHERE d.account_id=bot_runs.account_id AND d.run_id=bot_runs.id AND d.status IN ('pending','sending'))",account,run);}
}

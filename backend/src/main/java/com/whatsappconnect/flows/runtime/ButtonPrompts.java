package com.whatsappconnect.flows.runtime;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Recipient-locked durable prompt snapshots. All calls run in the worker transaction. */
public final class ButtonPrompts {
 private final JdbcTemplate db;private final JsonMapper json;
 public ButtonPrompts(JdbcTemplate db,JsonMapper json){this.db=db;this.json=json;}
 public record Selected(UUID id,UUID flow,long revision,String node,Map<String,String> variables,String button){}
 public UUID create(UUID account,UUID channel,UUID flow,long revision,UUID run,String sender,String node,Map<String,String> variables,Instant origin){UUID id=UUID.randomUUID();db.update("INSERT INTO public.bot_button_prompts(id,account_id,channel_id,flow_id,flow_revision,run_id,recipient,node_key,variables,expires_at) VALUES(?,?,?,?,?,?,?,?,?::jsonb,?)",id,account,channel,flow,revision,run,sender,node,json.writeValueAsString(variables),java.sql.Timestamp.from(origin.plus(Duration.ofHours(24))));return id;}
 public void cleanup(){db.update("UPDATE public.bot_button_prompts p SET status='cancelled' WHERE p.status IN ('queued','open') AND (p.expires_at<now() OR NOT EXISTS(SELECT 1 FROM public.flows f JOIN public.flow_channels fc ON fc.account_id=f.account_id AND fc.flow_id=f.id JOIN public.channels c ON c.account_id=fc.account_id AND c.id=fc.channel_id WHERE f.account_id=p.account_id AND f.id=p.flow_id AND f.status='active' AND f.revision=p.flow_revision AND c.id=p.channel_id AND c.enabled) OR p.status='queued' AND EXISTS(SELECT 1 FROM public.bot_runs r WHERE r.account_id=p.account_id AND r.id=p.run_id AND r.status IN ('failed','cancelled')))");}
 public void cancel(UUID account,UUID channel,String sender){db.update("UPDATE public.bot_button_prompts SET status='cancelled' WHERE account_id=? AND channel_id=? AND recipient=? AND status IN ('queued','open')",account,channel,sender);}
 public void consumedRun(UUID account,UUID run){db.update("UPDATE public.bot_button_prompts SET status='consumed' WHERE account_id=? AND run_id=? AND status='open'",account,run);}
 public void claimed(UUID account,UUID id){db.update("UPDATE public.bot_button_prompts SET started_at=clock_timestamp() WHERE account_id=? AND id=? AND status='queued'",account,id);}
 public void accepted(UUID account,UUID id,String provider){db.update("UPDATE public.bot_button_prompts SET status='open',provider_message_id=? WHERE account_id=? AND id=? AND status='queued'",provider,account,id);}
 public Selected select(UUID account,UUID channel,String sender,Instant time,Instant received,JsonNode message){
  String context=message.path("context").path("id").asString(""),button=message.path("interactive").path("button_reply").path("id").asString("");
  var rows=db.query("SELECT * FROM public.bot_button_prompts WHERE account_id=? AND channel_id=? AND recipient=? AND provider_message_id=? AND status='open' FOR UPDATE",(r,n)->{var vars=new HashMap<String,String>();json.readTree(r.getString("variables")).properties().forEach(e->vars.put(e.getKey(),e.getValue().asString()));Instant started=r.getTimestamp("started_at").toInstant();if(received.isBefore(started)||time.isBefore(started.truncatedTo(java.time.temporal.ChronoUnit.SECONDS)))return null;String prefix=r.getObject("id",UUID.class)+":";if(!button.startsWith(prefix))return null;return new Selected(r.getObject("id",UUID.class),r.getObject("flow_id",UUID.class),r.getLong("flow_revision"),r.getString("node_key"),vars,button.substring(prefix.length()));},account,channel,sender,context);
  return rows.isEmpty()?null:rows.getFirst();
 }
 public void consume(UUID account,UUID id){db.update("UPDATE public.bot_button_prompts SET status='consumed' WHERE account_id=? AND id=? AND status='open'",account,id);}
 public boolean inFlight(UUID account,UUID channel,String sender){return Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM public.bot_button_prompts p JOIN public.bot_deliveries d ON d.account_id=p.account_id AND d.run_id=p.run_id WHERE p.account_id=? AND p.channel_id=? AND p.recipient=? AND p.status='queued' AND d.status='sending')",Boolean.class,account,channel,sender));}
}

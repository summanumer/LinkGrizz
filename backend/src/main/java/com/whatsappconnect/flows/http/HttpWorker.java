package com.whatsappconnect.flows.http;
import java.time.*;
import java.util.*;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import com.whatsappconnect.flows.runtime.BotConversations;
import com.whatsappconnect.contacts.InboundContactValues;
import com.whatsappconnect.integrations.meta.CredentialCipher;
/** Claim/execute/apply are separate: network I/O never holds a database transaction. */
@Service @Profile("database")
public class HttpWorker {
 private final JdbcTemplate db;private final TransactionTemplate tx;private final HttpTransport transport;private final HttpKeys keys;private final CredentialCipher cipher;private final JsonMapper json=JsonMapper.builder().build();
 public HttpWorker(@Qualifier("workerDataSource")DataSource source,HttpTransport transport,HttpKeys keys,CredentialCipher cipher){db=new JdbcTemplate(source);tx=new TransactionTemplate(new JdbcTransactionManager(source));this.transport=transport;this.keys=keys;this.cipher=cipher;}
 private record Call(UUID id,UUID account,UUID flow,long revision,String node,UUID run,UUID channel,UUID inbound,String recipient,boolean test,UUID actor,int attempts,String snapshot,boolean interrupted){}
 private Call call(java.sql.ResultSet r,boolean interrupted)throws java.sql.SQLException{return new Call(r.getObject("id",UUID.class),r.getObject("account_id",UUID.class),r.getObject("flow_id",UUID.class),r.getLong("flow_revision"),r.getString("node_key"),r.getObject("run_id",UUID.class),r.getObject("channel_id",UUID.class),r.getObject("inbound_id",UUID.class),r.getString("recipient"),r.getBoolean("test"),r.getObject("actor_id",UUID.class),r.getInt("attempts"),r.getString("snapshot"),interrupted);}
 public boolean processOne(){
  var claimed=tx.execute(status->{
   // Bounded retention cleanup; payloads never persist beyond terminal processing.
   db.update("UPDATE public.bot_http_calls SET preview=NULL,preview_until=NULL WHERE id IN (SELECT id FROM public.bot_http_calls WHERE preview_until<now() LIMIT 100)");
   db.update("DELETE FROM public.bot_http_calls WHERE id IN (SELECT id FROM public.bot_http_calls WHERE created_at<now()-interval '30 days' AND status NOT IN ('pending','sending') LIMIT 100)");
   var stale=db.query("SELECT * FROM public.bot_http_calls WHERE status='sending' AND started_at<now()-interval '30 seconds' ORDER BY started_at LIMIT 1 FOR UPDATE SKIP LOCKED",(r,n)->call(r,true));if(!stale.isEmpty())return stale.getFirst();
   var rows=db.query("SELECT h.* FROM public.bot_http_calls h WHERE h.status='pending' AND h.available_at<=now() AND (h.test OR NOT EXISTS(SELECT 1 FROM public.bot_deliveries d WHERE d.account_id=h.account_id AND d.run_id=h.run_id AND d.status IN ('pending','sending'))) ORDER BY h.available_at,h.created_at,h.id LIMIT 1 FOR UPDATE OF h SKIP LOCKED",(r,n)->call(r,false));if(rows.isEmpty())return null;var c=rows.getFirst();
   if(!valid(c)){db.update("UPDATE public.bot_http_calls SET status='cancelled',snapshot=NULL,error='Bot, account access or reply window changed.',updated_at=clock_timestamp() WHERE account_id=? AND id=?",c.account(),c.id());return new Call(c.id(),c.account(),c.flow(),c.revision(),c.node(),c.run(),c.channel(),c.inbound(),c.recipient(),c.test(),c.actor(),c.attempts(),null,false);}
   db.update("UPDATE public.bot_http_calls SET status='sending',attempts=attempts+1,started_at=clock_timestamp(),updated_at=clock_timestamp() WHERE account_id=? AND id=?",c.account(),c.id());return new Call(c.id(),c.account(),c.flow(),c.revision(),c.node(),c.run(),c.channel(),c.inbound(),c.recipient(),c.test(),c.actor(),c.attempts()+1,c.snapshot(),false);
  });
  if(claimed==null)return false;if(claimed.snapshot()==null)return true;var c=claimed;HttpQueue.Snapshot snapshot;
  try{snapshot=HttpQueue.decrypt(json,cipher,c.account(),c.id(),c.snapshot());}catch(RuntimeException e){terminalCorrupt(c);return true;}
  if(c.interrupted()){apply(c,snapshot,null,"uncertain","The request was interrupted; the remote effect is unknown.",Map.of(),0);return true;}
  HttpTransport.Response response=null;Map<String,String> mapped=Map.of();String error=null;boolean retryable=false;long started=System.nanoTime();
  try{
   var request=snapshot.request();if(request==null){request=HttpRules.prepare(snapshot.config(),snapshot.values(),snapshot.contact());snapshot=new HttpQueue.Snapshot(snapshot.config(),snapshot.variables(),snapshot.values(),snapshot.contact(),request);String encrypted=HttpQueue.encrypt(json,cipher,c.account(),c.id(),snapshot);db.update("UPDATE public.bot_http_calls SET snapshot=?,address=? WHERE account_id=? AND id=? AND status='sending'",encrypted,HttpQueue.address(request.url()),c.account(),c.id());}
   response=transport.execute(request,keys.headers(c.account(),c.id(),request.body()));
   if(response.status()<200||response.status()>299){error="The server returned HTTP "+response.status()+".";retryable=Set.of(429,502,503,504).contains(response.status());}
   else {mapped=extractMappings(snapshot.config(),response.body());validateMappings(c.account(),snapshot.config(),mapped);}
  }catch(HttpTransport.TransportException e){error=e.getMessage();retryable=e.retryable();}
   catch(MappingFailure e){error=e.getMessage();}
   catch(IllegalArgumentException|com.whatsappconnect.shared.WorkspaceFeatureFailure e){error="A request or response mapping value is missing, too large or incompatible.";}
   catch(Exception e){error="The HTTP request could not be completed safely.";}
  if(error!=null&&retryable&&snapshot.config().retry()&&c.attempts()<2){var r=response;String safe=error;long duration=(System.nanoTime()-started)/1_000_000;tx.executeWithoutResult(status->{lock(c);if(!valid(c)){cancel(c);return;}db.update("UPDATE public.bot_http_calls SET status='pending',available_at=clock_timestamp()+interval '1 second',http_status=?,duration_ms=coalesce(duration_ms,0)+?,error=?,attempt_results=attempt_results||?::jsonb,updated_at=clock_timestamp() WHERE account_id=? AND id=? AND status='sending'",r==null?null:r.status(),duration,safe,attempt(c,r,duration,safe),c.account(),c.id());});return true;}
  apply(c,snapshot,response,error==null?"success":"failure",error,mapped,(System.nanoTime()-started)/1_000_000);return true;
 }
 private boolean valid(Call c){
  if(c.test())return Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM public.flows f JOIN public.profiles p ON p.account_id=f.account_id WHERE f.account_id=? AND f.id=? AND f.revision=? AND f.status='draft' AND p.user_id=? AND p.account_role IN ('agent','admin','owner')) AND EXISTS(SELECT 1 FROM public.bot_http_calls WHERE account_id=? AND id=? AND created_at>now()-interval '10 minutes')",Boolean.class,c.account(),c.flow(),c.revision(),c.actor(),c.account(),c.id()));
  return Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM public.bot_runs r JOIN public.flows f ON f.account_id=r.account_id AND f.id=r.flow_id JOIN public.flow_channels fc ON fc.account_id=f.account_id AND fc.flow_id=f.id AND fc.channel_id=r.channel_id JOIN public.channels ch ON ch.account_id=r.account_id AND ch.id=r.channel_id WHERE r.account_id=? AND r.id=? AND r.status='running' AND r.node_key=? AND r.expires_at>now() AND f.status='active' AND f.revision=? AND ch.enabled)",Boolean.class,c.account(),c.run(),c.node(),c.revision()));
 }
 private void lock(Call c){db.queryForObject("SELECT id FROM public.bot_http_calls WHERE account_id=? AND id=? FOR UPDATE",UUID.class,c.account(),c.id());if(!c.test())db.queryForObject("SELECT pg_advisory_xact_lock(hashtextextended(?,0))",Object.class,c.channel()+":"+c.recipient());db.queryForList("SELECT id FROM public.flows WHERE account_id=? AND id=? FOR SHARE",UUID.class,c.account(),c.flow());if(!c.test())db.queryForList("SELECT id FROM public.channels WHERE account_id=? AND id=? FOR SHARE",UUID.class,c.account(),c.channel());}
 private void cancel(Call c){db.update("UPDATE public.bot_http_calls SET status='cancelled',snapshot=NULL,error='Bot, account access or reply window changed.',updated_at=clock_timestamp() WHERE account_id=? AND id=?",c.account(),c.id());}
 private void apply(Call c,HttpQueue.Snapshot snapshot,HttpTransport.Response response,String result,String error,Map<String,String> mapped,long measured){
  try{tx.executeWithoutResult(status->{lock(c);String current=db.queryForObject("SELECT status FROM public.bot_http_calls WHERE account_id=? AND id=?",String.class,c.account(),c.id());if(!current.equals("sending"))return;if(!valid(c)){cancel(c);return;}
   String outcome=result,safe=error;var vars=new HashMap<>(snapshot.variables());Map<String,String> mappings=mapped;
   if(outcome.equals("success")){try{validateMappings(c.account(),snapshot.config(),mappings);}catch(RuntimeException e){outcome="failure";safe="A response mapping field changed or is incompatible.";mappings=Map.of();}}
   if(outcome.equals("success")&&!c.test()){
    Object point=status.createSavepoint();try{
     boolean custom=snapshot.config().mappings().stream().anyMatch(m->m.target().equals("custom"));
     if(custom&&db.queryForList("SELECT id FROM public.contacts WHERE account_id=? AND phone_normalized=? FOR UPDATE",UUID.class,c.account(),c.recipient()).size()!=1)throw new MappingFailure("The contact for the response mappings no longer exists.");
     for(var m:snapshot.config().mappings()){String value=mappings.get(m.target()+":"+m.name());if(m.target().equals("variable"))vars.put("flow."+m.name(),value);else {int written=db.update("INSERT INTO public.contact_custom_values(account_id,contact_id,custom_field_id,value) SELECT ?,c.id,f.id,? FROM public.contacts c JOIN public.custom_fields f ON f.account_id=c.account_id WHERE c.account_id=? AND c.phone_normalized=? AND f.field_key=? ON CONFLICT(contact_id,custom_field_id) DO UPDATE SET value=EXCLUDED.value",c.account(),value,c.account(),c.recipient(),m.name());if(written!=1)throw new MappingFailure("Unable to save response path "+m.path()+" to custom field "+m.name()+".");}}
     status.releaseSavepoint(point);
    }catch(RuntimeException e){status.rollbackToSavepoint(point);status.releaseSavepoint(point);vars.clear();vars.putAll(snapshot.variables());outcome="failure";safe=e instanceof MappingFailure?e.getMessage():"A response mapping could not be saved; no values were changed.";mappings=Map.of();}
   }
   String preview=null;if(c.test()&&outcome.equals("success")){var visible=new LinkedHashMap<String,String>();mappings.forEach((name,value)->visible.put(name,name.toLowerCase(Locale.ROOT).matches(".*(token|secret|password|authorization|cookie|credential|api.?key).*")?"[hidden]":value));preview=cipher.encryptWorkspace(c.account(),"http-preview:"+c.id(),json.writeValueAsString(visible));}
   long duration=response==null?measured:response.durationMs();db.update("UPDATE public.bot_http_calls SET status=?,snapshot=NULL,http_status=?,duration_ms=coalesce(duration_ms,0)+?,error=?,preview=?,preview_until=CASE WHEN ?::text IS NULL THEN NULL ELSE clock_timestamp()+interval '10 minutes' END,mappings=?::jsonb,attempt_results=attempt_results||?::jsonb,updated_at=clock_timestamp() WHERE account_id=? AND id=?",outcome,response==null?null:response.status(),duration,safe,preview,preview,mappingResults(snapshot.config(),outcome,c.test(),safe),attempt(c,response,duration,safe),c.account(),c.id());
   if(!c.test()){var conversation=new BotConversations(db,json,cipher);var nodes=conversation.nodes(c.account(),c.flow());String next=outcome.equals("success")?snapshot.config().successNodeKey():snapshot.config().failureNodeKey();Instant time=db.queryForObject("SELECT expires_at-interval '24 hours' FROM public.bot_runs WHERE account_id=? AND id=?",(r,n)->r.getTimestamp(1).toInstant(),c.account(),c.run());var contact=InboundContactValues.snapshot(db,c.account(),c.recipient(),"");conversation.advance(c.account(),c.channel(),c.flow(),c.revision(),c.run(),c.inbound(),c.recipient(),time,nodes,next,vars,contact);}
  });}catch(RuntimeException e){terminalCorrupt(c);}
 }
 private static final class MappingFailure extends RuntimeException{MappingFailure(String message){super(message);}}
 private Map<String,String> extractMappings(HttpConfig c,byte[] body){var result=new LinkedHashMap<String,String>();for(var m:c.mappings()){try{var one=new HttpConfig(c.method(),c.url(),c.headers(),c.bodyType(),c.body(),c.retry(),List.of(m),c.successNodeKey(),c.failureNodeKey());result.putAll(HttpRules.extract(one,body));}catch(IllegalArgumentException e){throw new MappingFailure("Response path "+m.path()+" could not be saved to "+m.target()+" "+m.name()+"; it must resolve to a valid non-null scalar.");}}return result;}
 private String mappingResults(HttpConfig c,String outcome,boolean test,String error){var rows=new ArrayList<Map<String,Object>>();for(var m:c.mappings()){var row=new LinkedHashMap<String,Object>();row.put("path",m.path());row.put("target",m.target());row.put("name",m.name());row.put("status",outcome.equals("success")?(test?"preview":"saved"):"not_saved");row.put("error",outcome.equals("success")?null:error);rows.add(row);}return json.writeValueAsString(rows);}
 private String attempt(Call c,HttpTransport.Response response,long duration,String error){var item=new LinkedHashMap<String,Object>();item.put("attempt",c.attempts());item.put("httpStatus",response==null?null:response.status());item.put("durationMs",duration);item.put("error",error);item.put("responseBytes",response==null?0:response.body().length);item.put("contentType",response==null?null:Objects.toString(response.contentType(),"").substring(0,Math.min(100,Objects.toString(response.contentType(),"").length())));return json.writeValueAsString(List.of(item));}
 private void terminalCorrupt(Call c){tx.executeWithoutResult(status->{db.update("UPDATE public.bot_http_calls SET status='failure',snapshot=NULL,error='Unable to apply the HTTP result safely.',updated_at=clock_timestamp() WHERE account_id=? AND id=? AND status='sending'",c.account(),c.id());if(c.run()!=null)db.update("UPDATE public.bot_runs SET status='failed',updated_at=clock_timestamp() WHERE account_id=? AND id=? AND status='running'",c.account(),c.run());});}
 private void validateMappings(UUID account,HttpConfig config,Map<String,String> mapped){for(var m:config.mappings())if(m.target().equals("custom")){String value=mapped.get("custom:"+m.name());var fields=db.query("SELECT field_type,field_options::text FROM public.custom_fields WHERE account_id=? AND field_key=? FOR SHARE",(r,n)->{String type=r.getString(1);switch(type){case "number"->{if(!value.matches("-?[0-9]+(?:\\.[0-9]+)?"))throw new IllegalArgumentException();new java.math.BigDecimal(value);}case "date"->{if(!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))throw new IllegalArgumentException();java.time.LocalDate.parse(value);}case "dropdown"->{boolean found=false;for(var item:json.readTree(r.getString(2)))if(item.asString().equals(value))found=true;if(!found)throw new IllegalArgumentException();}default->{}}return true;},account,m.name());if(fields.size()!=1)throw new IllegalArgumentException("Missing destination field");}}
 @Configuration(proxyBeanMethods=false) @Profile("database & !test") @ConditionalOnProperty(name="wc.automation.enabled",havingValue="true",matchIfMissing=true)
 public static class Polling {
  private final HttpWorker worker;public Polling(HttpWorker worker){this.worker=worker;}
  @Bean(name="taskScheduler")public org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler botScheduler(){var scheduler=new org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler();scheduler.setPoolSize(1);scheduler.setThreadNamePrefix("automation-meta-");return scheduler;}
  @Bean(name="httpScheduler")public org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler scheduler(){var scheduler=new org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler();scheduler.setPoolSize(1);scheduler.setThreadNamePrefix("automation-http-");return scheduler;}
  @Scheduled(scheduler="httpScheduler",fixedDelayString="${wc.automation.http-poll-ms:1000}")public void poll(){try{for(int i=0;i<3&&worker.processOne();i++){}}catch(Exception ignored){/* durable queue retries polling; no sensitive exception logs */}}
 }
}
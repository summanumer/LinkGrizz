package com.whatsappconnect.flows.http;

import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.whatsappconnect.auth.SessionService;
import com.whatsappconnect.database.*;
import com.whatsappconnect.shared.WorkspaceFeatureFailure;

@RestController @Profile("database") @RequestMapping("/api/workspace")
public final class HttpWorkspaceController {
 private final HttpKeys keys;private final AccountTransactions accounts;
 public HttpWorkspaceController(HttpKeys keys,AccountTransactions accounts){this.keys=keys;this.accounts=accounts;}
 private <T> ResponseEntity<T> response(T body){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);}
 @GetMapping("/http-signing") public ResponseEntity<?> status(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view){return response(keys.status(view.user().id()));}
 @PostMapping("/http-signing/reveal") public ResponseEntity<?> reveal(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view){return response(keys.reveal(view.user().id()));}
 @PostMapping("/http-signing/rotate") public ResponseEntity<?> rotate(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view){return response(keys.rotate(view.user().id()));}
 public record Contact(UUID id,String fullName,String phone){}
 public record Contacts(List<Contact> contacts,String nextCursor){}
 @GetMapping("/http-contacts") public ResponseEntity<?> contacts(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="") String cursor){
  if(q.length()>100||cursor.length()>36)throw new WorkspaceFeatureFailure(400,"Use a shorter search or a valid contact cursor.");UUID after;
  try{after=cursor.isEmpty()?null:UUID.fromString(cursor);if(after!=null&&!after.toString().equals(cursor))throw new IllegalArgumentException();}catch(IllegalArgumentException e){throw new WorkspaceFeatureFailure(400,"Choose a valid contact cursor.");}
  String search="%"+q.replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%";
  return response(accounts.withAccount(view.user().id(),AccountRole.AGENT,s->{
   var rows=s.jdbc().query("SELECT id,coalesce(nullif(trim(coalesce(first_name,'')||' '||coalesce(last_name,'')),''),name,'') AS full_name,phone_normalized FROM public.contacts WHERE account_id=? AND (?::uuid IS NULL OR id>?::uuid) AND (coalesce(name,'') ILIKE ? ESCAPE '\\' OR coalesce(first_name,'') ILIKE ? ESCAPE '\\' OR coalesce(last_name,'') ILIKE ? ESCAPE '\\' OR phone ILIKE ? ESCAPE '\\' OR coalesce(email,'') ILIKE ? ESCAPE '\\') ORDER BY id LIMIT 51",(r,n)->new Contact(r.getObject("id",UUID.class),r.getString("full_name"),r.getString("phone_normalized")),s.context().accountId(),after,after,search,search,search,search,search);
   boolean more=rows.size()>50;var page=List.copyOf(rows.subList(0,Math.min(50,rows.size())));return new Contacts(page,more?page.getLast().id().toString():null);
  }));
 }
}

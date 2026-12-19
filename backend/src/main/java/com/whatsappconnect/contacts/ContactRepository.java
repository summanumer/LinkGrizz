package com.whatsappconnect.contacts;

import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Repository;
import com.whatsappconnect.database.AccountTransactions.AccountScope;
import com.whatsappconnect.shared.WorkspaceFeatureFailure;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class ContactRepository {
 private final JsonMapper json=JsonMapper.builder().build();
 public record Field(UUID id,String name,String key,String type,String description,List<String> options,Instant createdAt){}
 public record Contact(UUID id,String phone,String firstName,String lastName,String fullName,String email,String country,Map<String,String> values){}
 public List<Field> fields(AccountScope s){return s.jdbc().query("SELECT * FROM public.custom_fields WHERE account_id=? ORDER BY created_at,id",(r,n)->{var options=new ArrayList<String>();if(r.getString("field_options")!=null)json.readTree(r.getString("field_options")).forEach(v->options.add(v.asString()));return new Field(r.getObject("id",UUID.class),r.getString("field_name"),r.getString("field_key"),r.getString("field_type"),r.getString("description"),options,r.getTimestamp("created_at").toInstant());},s.context().accountId());}
 public Field createField(AccountScope s,ContactController.FieldInput input){UUID id=UUID.randomUUID();s.jdbc().update("INSERT INTO public.custom_fields(id,user_id,account_id,field_name,field_key,field_type,description,field_options) VALUES(?,?,?,?,?,?,?,?::jsonb)",id,s.context().userId(),s.context().accountId(),input.name().strip(),input.key(),input.type(),input.description(),json.writeValueAsString(input.options()==null?List.of():input.options()));return fields(s).stream().filter(f->f.id().equals(id)).findFirst().orElseThrow();}
 public Contact get(AccountScope s,UUID id){var rows=s.jdbc().query("SELECT * FROM public.contacts WHERE account_id=? AND id=?",(r,n)->{
  String first=Objects.toString(r.getString("first_name"),""),last=Objects.toString(r.getString("last_name"),""),name=(first+" "+last).strip();
  return new Contact(id,r.getString("phone_normalized"),first,last,name.isEmpty()?Objects.toString(r.getString("name"),""):name,Objects.toString(r.getString("email"),""),Objects.toString(r.getString("country"),""),new LinkedHashMap<>());
 },s.context().accountId(),id);if(rows.isEmpty())throw new WorkspaceFeatureFailure(404,"Contact not found in this workspace.");var contact=rows.getFirst();
 s.jdbc().query("SELECT f.field_key,v.value FROM public.contact_custom_values v JOIN public.custom_fields f ON f.account_id=v.account_id AND f.id=v.custom_field_id WHERE v.account_id=? AND v.contact_id=?",r->{contact.values().put(r.getString(1),Objects.toString(r.getString(2),""));},s.context().accountId(),id);return contact;}
 public List<Contact> list(AccountScope s,String query){String q="%"+query.replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%";return s.jdbc().queryForList("SELECT id FROM public.contacts WHERE account_id=? AND (coalesce(name,'') ILIKE ? OR phone ILIKE ? OR coalesce(email,'') ILIKE ?) ORDER BY updated_at DESC,id LIMIT 100",UUID.class,s.context().accountId(),q,q,q).stream().map(id->get(s,id)).toList();}
 public Contact save(AccountScope s,UUID id,ContactController.ContactInput input,boolean creating){
  if(!creating)get(s,id);String phone=input.phone().replaceAll("[^0-9]","");String full=(input.firstName()+" "+input.lastName()).strip();
  if(creating)s.jdbc().update("INSERT INTO public.contacts(id,user_id,account_id,phone,name,first_name,last_name,email,country) VALUES(?,?,?,?,?,?,?,?,?)",id,s.context().userId(),s.context().accountId(),phone,full,input.firstName(),input.lastName(),input.email(),input.country());
  else s.jdbc().update("UPDATE public.contacts SET phone=?,name=?,first_name=?,last_name=?,email=?,country=?,updated_at=clock_timestamp() WHERE account_id=? AND id=?",phone,full,input.firstName(),input.lastName(),input.email(),input.country(),s.context().accountId(),id);
  // PUT replaces this contact's custom values atomically; absent values are cleared.
  s.jdbc().update("DELETE FROM public.contact_custom_values WHERE account_id=? AND contact_id=?",s.context().accountId(),id);
  for(var field:fields(s)){String value=input.values().get(field.key());if(value!=null&&!value.isBlank())s.jdbc().update("INSERT INTO public.contact_custom_values(account_id,contact_id,custom_field_id,value) VALUES(?,?,?,?)",s.context().accountId(),id,field.id(),value);}
  return get(s,id);
 }
}

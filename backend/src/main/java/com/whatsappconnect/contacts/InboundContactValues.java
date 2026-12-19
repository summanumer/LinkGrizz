package com.whatsappconnect.contacts;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;

/** Called only by the privileged webhook worker with an already resolved workspace. */
public final class InboundContactValues {
 private InboundContactValues(){}
 public static Map<String,String> snapshot(JdbcTemplate db,UUID account,String phone,String displayName){
  String name=Objects.toString(displayName,"").strip();if(name.length()>200)name=name.substring(0,200);int space=name.indexOf(' ');String first=space<0?name:name.substring(0,space),last=space<0?"":name.substring(space+1).strip();
  UUID id=db.queryForObject("""
   INSERT INTO public.contacts(user_id,account_id,phone,name,first_name,last_name)
   SELECT owner_user_id,id,?,?,?,? FROM public.accounts WHERE id=?
   ON CONFLICT(account_id,phone_normalized) WHERE phone_normalized<>'' DO UPDATE SET updated_at=contacts.updated_at
   RETURNING id
   """,UUID.class,phone,name,first,last,account);
  var values=db.queryForObject("SELECT first_name,last_name,name,email,phone_normalized,country FROM public.contacts WHERE account_id=? AND id=?",(r,n)->{
   var result=new HashMap<String,String>();String f=Objects.toString(r.getString(1),""),l=Objects.toString(r.getString(2),""),full=(f+" "+l).strip();result.put("contact.first_name",f);result.put("contact.last_name",l);result.put("contact.full_name",full.isEmpty()?Objects.toString(r.getString(3),""):full);result.put("contact.email",Objects.toString(r.getString(4),""));result.put("contact.phone",r.getString(5));result.put("contact.country",Objects.toString(r.getString(6),""));return result;
  },account,id);
  db.query("SELECT f.field_key,v.value FROM public.contact_custom_values v JOIN public.custom_fields f ON f.account_id=v.account_id AND f.id=v.custom_field_id WHERE v.account_id=? AND v.contact_id=?",r->{values.put("custom."+r.getString(1),Objects.toString(r.getString(2),""));},account,id);return values;
 }
}

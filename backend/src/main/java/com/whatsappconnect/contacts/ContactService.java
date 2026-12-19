package com.whatsappconnect.contacts;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import com.whatsappconnect.database.*;
import com.whatsappconnect.shared.WorkspaceFeatureFailure;

@Service @Profile("database")
public class ContactService {
 private final AccountTransactions accounts;private final ContactRepository repository;
 public ContactService(AccountTransactions accounts,ContactRepository repository){this.accounts=accounts;this.repository=repository;}
 public record Fields(List<ContactRepository.Field> fields,boolean canManage){}
 public record Variable(String key,String label,String group,String type){}
 public Fields fields(UUID user){return accounts.withAccount(user,AccountRole.VIEWER,s->new Fields(repository.fields(s),s.context().role().ordinal()>=AccountRole.ADMIN.ordinal()));}
 public List<Variable> variables(UUID user){return accounts.withAccount(user,AccountRole.VIEWER,s->{var values=new ArrayList<Variable>();for(String key:List.of("first_name","last_name","full_name","email","phone","country"))values.add(new Variable("contact."+key,ContactVariables.BUILT_INS.get(key),"Contact","text"));for(var f:repository.fields(s))values.add(new Variable("custom."+f.key(),f.name(),"Custom fields",f.type()));return values;});}
 public ContactRepository.Field createField(UUID user,ContactController.FieldInput input){return accounts.withAccount(user,AccountRole.ADMIN,s->{
  if(ContactVariables.BUILT_INS.containsKey(input.key()))throw new WorkspaceFeatureFailure(400,"This Field ID is reserved for a built-in contact value.");
  var options=input.options()==null?List.<String>of():input.options();if(input.type().equals("dropdown")&&(options.isEmpty()||options.stream().anyMatch(v->v.isBlank())||new HashSet<>(options).size()!=options.size()))throw new WorkspaceFeatureFailure(400,"Add unique, nonempty dropdown options.");
  if(!input.type().equals("dropdown")&&!options.isEmpty())throw new WorkspaceFeatureFailure(400,"Only dropdown fields have options.");return repository.createField(s,input);
 });}
 public List<ContactRepository.Contact> list(UUID user,String q){return accounts.withAccount(user,AccountRole.VIEWER,s->repository.list(s,q));}
 public ContactRepository.Contact get(UUID user,UUID id){return accounts.withAccount(user,AccountRole.VIEWER,s->repository.get(s,id));}
 public ContactRepository.Contact save(UUID user,UUID id,ContactController.ContactInput input,boolean creating){return accounts.withAccount(user,AccountRole.AGENT,s->{
  String phone=input.phone().replaceAll("[^0-9]","");if(!input.phone().matches("[+0-9 ()-]+")||!phone.matches("[0-9]{5,20}"))throw new WorkspaceFeatureFailure(400,"Enter a phone number with country code.");
  var fields=repository.fields(s);var known=new HashSet<String>();for(var f:fields){known.add(f.key());String value=input.values().get(f.key());if(value==null||value.isBlank())continue;
   try{switch(f.type()){case "number"->{if(!value.matches("-?[0-9]+(?:\\.[0-9]+)?"))throw new IllegalArgumentException();new BigDecimal(value);}case "date"->{if(!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))throw new IllegalArgumentException();LocalDate.parse(value);}case "dropdown"->{if(!f.options().contains(value))throw new IllegalArgumentException();}default->{}}}catch(Exception e){throw new WorkspaceFeatureFailure(400,"Enter a valid "+f.type()+" value for "+f.name()+".");}
  }
  if(!known.containsAll(input.values().keySet()))throw new WorkspaceFeatureFailure(400,"Choose custom fields defined in this workspace.");return repository.save(s,id,input,creating);
 });}
}

package com.whatsappconnect.contacts;

import java.util.*;
import java.util.regex.*;
import com.whatsappconnect.shared.WorkspaceFeatureFailure;

/** Literal, bounded, single-pass substitution. Values are never evaluated as expressions. */
public final class ContactVariables {
 private ContactVariables(){}
 public static final Map<String,String> BUILT_INS=Map.of("first_name","First name","last_name","Last name","full_name","Full name","email","Email","phone","Phone number","country","Country");
 private static final Pattern TOKEN=Pattern.compile("\\{\\{([^{}]*)}}");
 public static void validate(String template,Set<String> custom){
  validate(template,custom,Set.of());
 }
 public static void validate(String template,Set<String> custom,Set<String> flow){
  if(template==null)return;var m=TOKEN.matcher(template);while(m.find()){
   String key=m.group(1).strip();boolean known=key.startsWith("contact.")&&BUILT_INS.containsKey(key.substring(8))||key.startsWith("custom.")&&custom.contains(key.substring(7))||key.startsWith("flow.")&&flow.contains(key.substring(5));
   if(!known)throw new WorkspaceFeatureFailure(400,"Choose an existing contact value from Insert a value.");
  }
  String rest=TOKEN.matcher(template).replaceAll("");if(rest.contains("{{")||rest.contains("}}"))throw new WorkspaceFeatureFailure(400,"Complete or remove the contact-value placeholder.");
 }
 public static String render(String template,Map<String,String> values,int maximum){
  if(template==null)return "";var m=TOKEN.matcher(template);var output=new StringBuilder();int at=0;
  while(m.find()){output.append(template,at,m.start()).append(values.getOrDefault(m.group(1).strip(),""));at=m.end();if(output.length()>maximum)throw new WorkspaceFeatureFailure(400,"A contact value makes the reply too long.");}
  output.append(template,at,template.length());if(output.length()>maximum)throw new WorkspaceFeatureFailure(400,"A contact value makes the reply too long.");return output.toString();
 }
}

package com.whatsappconnect.flows;
import java.util.*;
import com.whatsappconnect.contacts.ContactVariables;
import com.whatsappconnect.database.AccountTransactions.AccountScope;
import tools.jackson.databind.json.JsonMapper;

/** Workspace references and definite variable availability across all incoming branches. */
final class FlowActivation {
 private FlowActivation(){}
 static void validate(AccountScope scope,List<FlowGraph.Node> nodes){
  var fields=new HashSet<>(scope.jdbc().queryForList("SELECT field_key FROM public.custom_fields WHERE account_id=?",String.class,scope.context().accountId()));var available=FlowPaths.available(nodes);
  for(var node:FlowGraph.steps(nodes)){var variables=available.getOrDefault(node.key(),Set.of());ContactVariables.validate(node.text(),fields,variables);
   if(node.type().equals("http_request")){var h=node.httpRequest();ContactVariables.validate(h.url(),fields,variables);for(var header:h.headers())ContactVariables.validate(header.value(),fields,variables);if("custom".equals(h.bodyType()))ContactVariables.validate(h.body(),fields,variables);for(var m:h.mappings())if("custom".equals(m.target())&&!fields.contains(m.name()))throw FlowGraph.invalid("Choose an existing workspace custom field for each HTTP reply value.");}
   if(node.type().equals("send_link_button")){ContactVariables.validate(node.linkButton().url(),fields,variables);ContactVariables.validate(node.linkButton().footer(),fields,variables);}
   if(node.type().equals("send_media"))media(scope,node.media(),fields,variables);
   if(node.type().equals("ask_buttons")){ContactVariables.validate(node.buttons().footer(),fields,variables);if(node.buttons().header()!=null)media(scope,node.buttons().header(),fields,variables);}
   if(node.type().equals("ask_question")){var q=node.question();ContactVariables.validate(q.invalidReply(),fields,variables);if(q.customField()!=null&&!q.customField().isBlank()){
     var types=scope.jdbc().query("SELECT field_type,field_options::text FROM public.custom_fields WHERE account_id=? AND field_key=?",(r,n)->{var options=new ArrayList<String>();if(r.getString(2)!=null)JsonMapper.builder().build().readTree(r.getString(2)).forEach(v->options.add(v.asString()));return QuestionRules.compatible(r.getString(1),options,q);},scope.context().accountId(),q.customField());if(types.size()!=1||!types.getFirst())throw FlowGraph.invalid("Choose a compatible custom field in this workspace.");
   }}
  }
 }
 private static void media(AccountScope scope,FlowGraph.Media media,Set<String> fields,Set<String> variables){ContactVariables.validate(media.url(),fields,variables);ContactVariables.validate(media.caption(),fields,variables);ContactVariables.validate(media.filename(),fields,variables);if(media.assetId()!=null&&!Boolean.TRUE.equals(scope.jdbc().queryForObject("SELECT EXISTS(SELECT 1 FROM public.automation_media WHERE account_id=? AND id=? AND media_type=?)",Boolean.class,scope.context().accountId(),media.assetId(),media.type())))throw FlowGraph.invalid("Choose a matching media file in this workspace.");}
}

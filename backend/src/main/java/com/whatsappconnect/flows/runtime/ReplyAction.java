package com.whatsappconnect.flows.runtime;

import java.util.*;
import com.whatsappconnect.contacts.ContactVariables;
import com.whatsappconnect.flows.FlowGraph;
import com.whatsappconnect.flows.QuestionRules;
import com.whatsappconnect.media.MediaRules;
import com.whatsappconnect.shared.WorkspaceFeatureFailure;

/** Immutable resolved reply contents captured when inbound work is queued. */
public record ReplyAction(String type,String text,UUID assetId,String url,String caption,String filename,String buttonText,String footer,List<String> options,ButtonPayload buttons){
 public record ButtonPayload(UUID promptId,List<FlowGraph.Button> choices,String headerType,boolean carryOn){}
 public ReplyAction(String type,String text,UUID assetId,String url,String caption,String filename,String buttonText,String footer,List<String> options){this(type,text,assetId,url,caption,filename,buttonText,footer,options,null);}
 public ReplyAction withPrompt(UUID id){return new ReplyAction(type,text,assetId,url,caption,filename,buttonText,footer,options,new ButtonPayload(id,buttons.choices(),buttons.headerType(),buttons.carryOn()));}
 public ReplyAction(String type,String text,UUID assetId,String url,String caption,String filename,String buttonText,String footer){this(type,text,assetId,url,caption,filename,buttonText,footer,null);}
 public ReplyAction(String type,String text,UUID assetId,String url,String caption,String filename){this(type,text,assetId,url,caption,filename,null,null);}

 public static ReplyAction resolve(FlowGraph.Node node,Map<String,String> values){
  if(node.type().equals("ask_buttons")){var b=node.buttons();String text=ContactVariables.render(node.text(),values,1024),footer=ContactVariables.render(b.footer(),values,60);if(text.isBlank())throw new WorkspaceFeatureFailure(400,"Button prompt is empty.");var h=b.header();String url=h==null||h.assetId()!=null?"":ContactVariables.render(h.url(),values,2048);if(h!=null&&h.assetId()==null)MediaRules.url(url);return new ReplyAction("buttons",text,h==null?null:h.assetId(),url,null,h==null?"":ContactVariables.render(h.filename(),values,255),null,footer,null,new ButtonPayload(null,b.choices(),h==null?null:h.type(),b.carryOn()));}
  if(node.type().equals("ask_question")){var q=node.question();String text=ContactVariables.render(QuestionRules.prompt(node.text(),q.allowSkip()),values,1024);if(text.isBlank())throw new WorkspaceFeatureFailure(400,"Question is empty.");return new ReplyAction("question",text,null,null,null,null,null,null,q.expected().equals("choice")?q.options():List.of());}
  if(node.type().equals("send_message")){String text=ContactVariables.render(node.text(),values,4096);if(text.isBlank())throw new WorkspaceFeatureFailure(400,"A resolved message is empty.");return new ReplyAction("text",text,null,null,null,null);}
  if(node.type().equals("send_link_button")){var link=node.linkButton();String text=ContactVariables.render(node.text(),values,1024),url=ContactVariables.render(link.url(),values,2048),footer=ContactVariables.render(link.footer(),values,60);com.whatsappconnect.flows.LinkButtonRules.resolved(text,link.buttonText(),url,footer);return new ReplyAction("cta_url",text,null,url,null,null,link.buttonText(),footer);}
  var media=node.media();String url=media.assetId()==null?ContactVariables.render(media.url(),values,2048):"";if(media.assetId()==null)MediaRules.url(url);
  return new ReplyAction(media.type(),null,media.assetId(),url,ContactVariables.render(media.caption(),values,1024),ContactVariables.render(media.filename(),values,255));
 }
}

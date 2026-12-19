package com.whatsappconnect.flows;

import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import com.whatsappconnect.media.MediaRules;
import com.whatsappconnect.flows.http.*;

/** Version-one graph: one connected path, typed text/media sends. */
public final class FlowGraph {
 private FlowGraph(){}
 public record Media(@NotNull @Pattern(regexp="image|video|audio|document") String type,@Size(max=2048) String url,UUID assetId,@Size(max=1024) String caption,@Size(max=255) String filename){}
 public record Button(@NotNull @Pattern(regexp="[a-zA-Z0-9_-]{1,80}") String id,@NotNull @Size(max=20) String label,@NotNull @Size(max=80) String nextNodeKey){}
 public record Buttons(@NotNull @Size(max=3) List<@Valid @NotNull Button> choices,@Size(max=1000) String footer,boolean carryOn,@Valid Media header){}
 public record Question(@NotNull @Pattern(regexp="text|email|phone|number|choice") String expected,@NotNull @Size(max=50) String variable,@NotNull @Size(max=10) List<@NotNull @Size(max=24) String> options,@Size(max=64) String customField,boolean allowSkip,@NotNull @Size(max=4096) String invalidReply){}
 public record LinkButton(@NotNull @Size(max=20) String buttonText,@Size(max=2048) String url,@Size(max=1000) String footer){}
 public record Node(@NotBlank @Pattern(regexp="[a-zA-Z0-9_-]{1,80}") String key,@NotNull @Pattern(regexp="start|send_message|send_media|send_link_button|ask_question|ask_buttons|http_request|end") String type,@NotNull @Size(max=4096) String text,@NotNull @Size(max=80) String nextNodeKey,@Min(-100000) @Max(100000) int x,@Min(-100000) @Max(100000) int y,@Valid Media media,@Valid LinkButton linkButton,@Valid Question question,@Valid Buttons buttons,@Valid HttpConfig httpRequest){
  public Node(String key,String type,String text,String nextNodeKey,int x,int y,Media media,LinkButton linkButton,Question question,Buttons buttons){this(key,type,text,nextNodeKey,x,y,media,linkButton,question,buttons,null);}
  public Node withHttp(HttpConfig http){return new Node(key,type,text,nextNodeKey,x,y,media,linkButton,question,buttons,http);}
  public Node(String key,String type,String text,String nextNodeKey,int x,int y,Media media,LinkButton linkButton,Question question){this(key,type,text,nextNodeKey,x,y,media,linkButton,question,null);}
  public Node(String key,String type,String text,String nextNodeKey,int x,int y,Media media,LinkButton linkButton){this(key,type,text,nextNodeKey,x,y,media,linkButton,null);}
  public Node(String key,String type,String text,String nextNodeKey,int x,int y,Media media){this(key,type,text,nextNodeKey,x,y,media,null);}

  public Node(String key,String type,String text,String nextNodeKey,int x,int y){this(key,type,text,nextNodeKey,x,y,null,null);}
 }
 public static void draft(List<Node> nodes){
  if(nodes==null||nodes.size()<2||nodes.size()>52)throw invalid("Use Start, End and up to 50 reply steps.");var keys=new HashSet<String>();int starts=0,ends=0;
  for(var n:nodes){if(!keys.add(n.key()))throw invalid("Each step must have a unique key.");if(n.type().equals("start"))starts++;if(n.type().equals("end")){ends++;if(!n.nextNodeKey().isEmpty())throw invalid("End cannot have an outgoing connection.");}
   if(n.type().equals("send_media")&&n.media()!=null){var m=n.media();if(m.assetId()!=null&&m.url()!=null&&!m.url().isBlank())throw invalid("Choose an uploaded file or a URL, not both.");if(m.type().equals("audio")&&m.caption()!=null&&!m.caption().isBlank())throw invalid("Audio messages do not have captions.");}
  }
  if(starts!=1||ends!=1)throw invalid("Keep exactly one Start and one End step.");String start=nodes.stream().filter(n->n.type().equals("start")).findFirst().orElseThrow().key();for(var n:nodes)for(String target:FlowPaths.targets(n))if(!target.isEmpty()&&(!keys.contains(target)||target.equals(start)))throw invalid("Connect to an existing step after Start.");
 }
 public static List<Node> steps(List<Node> nodes){draft(nodes);var sends=new ArrayList<Node>();for(var n:FlowPaths.ordered(nodes)){
   if(n.type().equals("http_request")){com.whatsappconnect.flows.http.HttpCallService.validate(n.httpRequest());sends.add(n);}
   if(n.type().equals("ask_buttons")){ButtonRules.configuration(n);sends.add(n);}
   if(n.type().equals("ask_question")){QuestionRules.configuration(n.question(),n.text());sends.add(n);}
   if(n.type().equals("send_message")){if(n.text().isBlank())throw invalid("Enter text for every message before activation.");sends.add(n);}
   if(n.type().equals("send_link_button")){var link=n.linkButton();if(link==null||n.text().isBlank()||link.buttonText()==null||link.buttonText().isBlank()||link.url()==null||link.url().isBlank())throw invalid("Add a message, button text and link URL before activation.");if(link.buttonText().length()>20)throw invalid("Button text must fit 20 characters.");if(!n.text().contains("{{")&&n.text().length()>1024)throw invalid("Link message must fit 1024 characters.");if(link.footer()!=null&&!link.footer().contains("{{")&&link.footer().length()>60)throw invalid("Footer must fit 60 characters.");if(!link.url().contains("{{"))LinkButtonRules.url(link.url());sends.add(n);}
   if(n.type().equals("send_media")){var m=n.media();if(m==null||m.assetId()==null&&(m.url()==null||m.url().isBlank()))throw invalid("Choose a file or media URL before activation.");if(m.assetId()==null&&!m.url().contains("{{"))MediaRules.url(m.url());sends.add(n);}
  }if(sends.isEmpty())throw invalid("Add a reply step.");return sends;}
 public static List<String> executable(List<Node> nodes){return steps(nodes).stream().map(Node::text).toList();}
 public static boolean matches(String body,List<String> keywords,String mode){String text=body.toLowerCase(Locale.ROOT);for(String keyword:keywords){String word=keyword.strip().toLowerCase(Locale.ROOT);if(word.isEmpty())continue;if(mode.equals("exact")&&text.strip().equals(word)||mode.equals("contains")&&text.contains(word)||mode.equals("has_word")&&java.util.regex.Pattern.compile("(?<![\\p{L}\\p{N}_])"+java.util.regex.Pattern.quote(word)+"(?![\\p{L}\\p{N}_])").matcher(text).find())return true;}return false;}
 static FlowFailure invalid(String message){return new FlowFailure(400,message);}
}

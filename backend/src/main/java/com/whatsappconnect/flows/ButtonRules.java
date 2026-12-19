package com.whatsappconnect.flows;
import java.util.*;
import com.whatsappconnect.media.MediaRules;

public final class ButtonRules {
 private ButtonRules(){}
 public static void labels(List<String> labels){if(labels==null||labels.isEmpty()||labels.size()>3||labels.stream().anyMatch(s->s==null||s.isBlank()||!s.equals(s.strip())||s.length()>20)||new HashSet<>(labels).size()!=labels.size())throw FlowGraph.invalid("Add 1–3 unique button labels of up to 20 characters.");}
 public static void configuration(FlowGraph.Node n){var b=n.buttons();if(b==null||n.text().isBlank())throw FlowGraph.invalid("Add a prompt and reply buttons.");labels(b.choices().stream().map(FlowGraph.Button::label).toList());if(b.choices().stream().map(FlowGraph.Button::id).distinct().count()!=b.choices().size())throw FlowGraph.invalid("Each button must have a unique ID.");
  if(!n.text().contains("{{")&&n.text().length()>1024||b.footer()!=null&&!b.footer().contains("{{")&&b.footer().length()>60)throw FlowGraph.invalid("Prompt must fit 1024 characters and footer 60 characters.");
  var h=b.header();if(h!=null){if(!Set.of("image","video","document").contains(h.type()))throw FlowGraph.invalid("Choose an image, video or document header.");if(h.assetId()!=null&&h.url()!=null&&!h.url().isBlank())throw FlowGraph.invalid("Choose an uploaded header or URL, not both.");if(h.assetId()==null){if(h.url()==null||h.url().isBlank())throw FlowGraph.invalid("Choose a header file or URL.");if(!h.url().contains("{{"))MediaRules.url(h.url());}}
 }
}

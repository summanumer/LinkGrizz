package com.whatsappconnect.flows;
import java.util.*;

/** Acyclic paths may branch at reply buttons and merge; variables must exist on every incoming path. */
public final class FlowPaths {
 private FlowPaths(){}
 public static List<String> targets(FlowGraph.Node n){if(n.type().equals("end"))return List.of();if(n.type().equals("http_request"))return n.httpRequest()==null?List.of("",""):List.of(Objects.toString(n.httpRequest().successNodeKey(),""),Objects.toString(n.httpRequest().failureNodeKey(),""));var result=new ArrayList<String>();result.add(n.nextNodeKey());if(n.type().equals("ask_buttons")&&n.buttons()!=null)for(var b:n.buttons().choices())result.add(b.nextNodeKey());return result;}
 public static List<FlowGraph.Node> ordered(List<FlowGraph.Node> nodes){
  var byKey=new HashMap<String,FlowGraph.Node>();nodes.forEach(n->byKey.put(n.key(),n));var colors=new HashMap<String,Integer>();var result=new ArrayList<FlowGraph.Node>();var start=nodes.stream().filter(n->n.type().equals("start")).findFirst().orElseThrow();visit(start.key(),byKey,colors,result);if(colors.size()!=nodes.size())throw FlowGraph.invalid("Connect every step from Start to End.");Collections.reverse(result);return result;
 }
 private static void visit(String key,Map<String,FlowGraph.Node> nodes,Map<String,Integer> colors,List<FlowGraph.Node> result){if(key==null||key.isBlank()||!nodes.containsKey(key))throw FlowGraph.invalid("Connect every option and next step to End.");int color=colors.getOrDefault(key,0);if(color==1)throw FlowGraph.invalid("Remove loops from this conversation.");if(color==2)return;colors.put(key,1);var node=nodes.get(key);for(String target:targets(node))visit(target,nodes,colors,result);colors.put(key,2);result.add(node);}
 public static Map<String,Set<String>> available(List<FlowGraph.Node> nodes){var before=new HashMap<String,Set<String>>();for(var n:ordered(nodes)){var after=new HashSet<>(before.getOrDefault(n.key(),Set.of()));if(n.type().equals("ask_question"))after.add(n.question().variable());for(String target:targets(n)){var edge=new HashSet<>(after);if(n.type().equals("http_request")&&target.equals(n.httpRequest().successNodeKey())&&!target.equals(n.httpRequest().failureNodeKey()))for(var m:n.httpRequest().mappings())if(m.target().equals("variable"))edge.add(m.name());if(before.containsKey(target))before.get(target).retainAll(edge);else before.put(target,new HashSet<>(edge));}}return before;}
}

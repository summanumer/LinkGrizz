package com.whatsappconnect.flows;

import java.math.BigDecimal;
import java.util.*;


/** Pure answer rules shared by activation and the durable conversation runtime. */
public final class QuestionRules {
 private QuestionRules(){}
 public static String answer(String type,String input,List<String> options){
  String value=Objects.toString(input,"").strip();if(value.isEmpty()||value.length()>4096)throw new IllegalArgumentException("Empty or oversized answer");
  switch(type){
   case "text" -> {}
   case "email" -> {try{if(value.length()>254||!value.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))throw new IllegalArgumentException();if(value.startsWith(".")||value.contains("..")||value.contains("<")||value.contains(">"))throw new IllegalArgumentException();}catch(Exception e){throw new IllegalArgumentException("Invalid email");}}
   case "phone" -> {if(!value.matches("[+0-9 ()-]+"))throw new IllegalArgumentException("Invalid phone");value=value.replaceAll("[^0-9]","");if(!value.matches("[1-9][0-9]{6,14}"))throw new IllegalArgumentException("Include country code");}
   case "number" -> {if(!value.matches("-?[0-9]+(?:\\.[0-9]+)?"))throw new IllegalArgumentException("Invalid number");new BigDecimal(value);}
   case "choice" -> {if(!options.contains(value))throw new IllegalArgumentException("Choose an option");}
   default -> throw new IllegalArgumentException("Unknown answer type");
  }return value;
 }
 public static void configuration(FlowGraph.Question q,String text){
  if(q==null||text.isBlank()||q.variable()==null||!q.variable().matches("[a-z][a-z0-9_]{0,49}")||q.invalidReply()==null||q.invalidReply().isBlank())throw FlowGraph.invalid("Add a question, answer variable and invalid-answer reply.");
  if(!Set.of("text","email","phone","number","choice").contains(q.expected()))throw FlowGraph.invalid("Choose an expected answer type.");
  if(q.expected().equals("choice")&&(q.options()==null||q.options().isEmpty()||q.options().size()>10||q.options().stream().anyMatch(s->s==null||s.isBlank()||!s.equals(s.strip())||s.length()>24||q.allowSkip()&&s.equalsIgnoreCase("skip"))||new HashSet<>(q.options()).size()!=q.options().size()))throw FlowGraph.invalid("Add 1–10 unique options of up to 24 characters; skip is reserved when skipping is enabled.");
  if(!text.contains("{{")&&prompt(text,q.allowSkip()).length()>1024||!q.invalidReply().contains("{{")&&q.invalidReply().length()>1024)throw FlowGraph.invalid("Question and invalid reply must fit 1024 characters, including the skip hint.");
 }
 public static String prompt(String text,boolean skip){return text+(skip?"\n\nType skip to skip this question.":"");}
 public static boolean compatible(String fieldType,List<String> fieldOptions,FlowGraph.Question q){return fieldType.equals("text")||fieldType.equals("number")&&q.expected().equals("number")||fieldType.equals("dropdown")&&q.expected().equals("choice")&&fieldOptions.containsAll(q.options());}
}

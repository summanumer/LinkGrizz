package com.whatsappconnect.flows.http;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
import tools.jackson.databind.json.JsonMapper;
/** Bounded literal templates and restricted response paths. Never evaluates expressions. */
public final class HttpRules {
 public static final int MAX_BYTES=256*1024;
 private static final JsonMapper JSON=JsonMapper.builder().build();
 private static final Set<String> METHODS=Set.of("GET","POST","PUT","PATCH","DELETE","HEAD","OPTIONS");
 private static final Set<String> RESERVED=Set.of("host","content-length","connection","keep-alive","proxy-authenticate","proxy-authorization","te","trailer","transfer-encoding","upgrade","idempotency-key","expect","accept-encoding");
 private static final Pattern TOKEN=Pattern.compile("\\{\\{\\s*((?:contact|custom|flow)\\.[a-zA-Z_][a-zA-Z0-9_]*)\\s*}}");
 private static final Pattern PATH=Pattern.compile("[A-Za-z_][A-Za-z0-9_-]*(?:(?:\\.[A-Za-z_][A-Za-z0-9_-]*)|(?:\\[(?:0|[1-9][0-9]{0,5})]))*");
 private static final Pattern PART=Pattern.compile("([A-Za-z_][A-Za-z0-9_-]*)|\\[([0-9]+)]");
 private HttpRules() {}
 public static void validate(HttpConfig c) {
  if(c==null||!METHODS.contains(c.method()==null?"":c.method()))throw invalid("Choose an HTTP method.");
  if(c.url()==null||c.url().isBlank()||c.url().length()>2048)throw invalid("Add an HTTPS address within 2048 characters.");
  template(c.url());if(!c.url().contains("{{"))url(c.url());
  validateHeaders(c.headers(),20,true);
  if(!Set.of("contact","custom").contains(c.bodyType()==null?"":c.bodyType()))throw invalid("Choose a request body type.");
  if(!Set.of("GET","HEAD").contains(c.method())&&c.bodyType().equals("custom")) {
   if(c.body()==null||c.body().getBytes(StandardCharsets.UTF_8).length>MAX_BYTES)throw invalid("Request body exceeds 256 KiB.");
   transform(parse(c.body().getBytes(StandardCharsets.UTF_8)),null);
  }
  if(c.mappings().size()>20)throw invalid("Use at most 20 response mappings.");
  Set<String> destinations=new HashSet<>();
  for(var m:c.mappings()) {
   if(m==null||m.path()==null||m.path().length()>256||!PATH.matcher(m.path()).matches()||parts(m.path()).size()>20)throw invalid("Use a response property path with at most 20 levels.");
   if(!Set.of("variable","custom").contains(m.target()==null?"":m.target())||m.name()==null||!m.name().matches("[a-zA-Z_][a-zA-Z0-9_]{0,63}"))throw invalid("Choose a valid response destination.");
   if(m.target().equals("custom")&&Set.of("id","phone","first_name","last_name","full_name","name","email","country","opt_in").contains(m.name()))throw invalid("Built-in contact fields cannot be changed here.");
   if(!destinations.add(m.target()+":"+m.name()))throw invalid("Response destinations must be unique.");
  }
 }
 public static HttpTransport.Request prepare(HttpConfig c,Map<String,String> values,Map<String,Object> contact) {
  validate(c);String address=render(c.url(),values,2048);url(address);
  var headers=new LinkedHashMap<String,String>();for(var h:c.headers()){String v=render(h.value(),values,1000);headerValue(v);headers.put(h.name(),v);}
  byte[] body=new byte[0];
  if(!Set.of("GET","HEAD").contains(c.method())) {
   Object content=c.bodyType().equals("contact")?contact:transform(parse(c.body().getBytes(StandardCharsets.UTF_8)),values);
   body=JSON.writeValueAsBytes(content);
   if(headers.keySet().stream().noneMatch(k->k.equalsIgnoreCase("Content-Type")))headers.put("Content-Type","application/json");
  }
  if(body.length>MAX_BYTES)throw invalid("Request body exceeds 256 KiB.");
  return new HttpTransport.Request(c.method(),address,headers,body);
 }
 public static Map<String,String> extract(HttpConfig c,byte[] body) {
  validate(c);if(body.length>MAX_BYTES)throw invalid("Response body exceeds 256 KiB.");
  if(c.mappings().isEmpty())return Map.of();Object root=parse(body);var result=new LinkedHashMap<String,String>();
  for(var m:c.mappings()) {
   Object value=root;
   for(Object part:parts(m.path())) {
    if(part instanceof String key&&value instanceof Map<?,?> map)value=map.get(key);
    else if(part instanceof Integer index&&value instanceof List<?> list&&index<list.size())value=list.get(index);
    else throw invalid("A response mapping path is missing.");
   }
   if(!(value instanceof String||value instanceof Number||value instanceof Boolean))throw invalid("Response mappings require a non-null scalar value.");
   String text=value.toString();if(text.length()>4096)throw invalid("A mapped response value exceeds 4096 characters.");result.put(m.target()+":"+m.name(),text);
  }
  return Collections.unmodifiableMap(result);
 }
 public static URI url(String text) {
  try {
   if(text==null||text.length()>2048||text.chars().anyMatch(c->c<=32||c==127))throw invalid("Use a public HTTPS address.");
   URI u=URI.create(text);String host=u.getHost();
   if(!"https".equalsIgnoreCase(u.getScheme())||host==null||u.getRawUserInfo()!=null||u.getRawFragment()!=null||u.getPort()==0||u.getPort()>65535)throw invalid("Use a public HTTPS address without credentials or fragments.");
   String bare=host.replace("[","").replace("]","");
   if(bare.contains(":")||bare.matches("[0-9.]+")) {if(!HttpTransport.isPublic(InetAddress.getByName(bare)))throw invalid("This destination address is blocked.");}
   else if(!bare.contains(".")||bare.endsWith(".")||bare.toLowerCase(Locale.ROOT).endsWith(".localhost")||bare.toLowerCase(Locale.ROOT).endsWith(".local"))throw invalid("Use a public HTTPS hostname.");
   return u;
  }catch(IllegalArgumentException e){throw invalid("Use a public HTTPS address without credentials or fragments.");}catch(UnknownHostException e){throw invalid("This destination address is blocked.");}
 }
 static void validateHeaders(List<HttpConfig.Header> headers,int maximum,boolean templates) {
  if(headers.size()>maximum)throw invalid("Use at most 20 HTTP headers.");
  Set<String> names=new HashSet<>();
  for(var h:headers) {
   if(h==null||h.name()==null||!h.name().matches("[!#$%&'*+.^_`|~0-9A-Za-z-]{1,100}"))throw invalid("Use a valid HTTP header name.");
   String name=h.name().toLowerCase(Locale.ROOT);
   if(RESERVED.contains(name)||name.startsWith("x-whatsapp-connect-")||name.startsWith("proxy-"))throw invalid("This HTTP header is reserved.");
   if(!names.add(name))throw invalid("HTTP header names must be unique.");
   headerValue(h.value());if(templates)template(h.value());
  }
 }
 static void headerValue(String v){if(v==null||v.length()>1000||v.chars().anyMatch(ch->ch<32&&ch!=9||ch==127))throw invalid("Use an HTTP header value within 1000 characters and without control characters.");}
 private static Object parse(byte[] body){try{return JSON.readValue(body,Object.class);}catch(Exception e){throw invalid("Use valid JSON for the request or mapped response.");}}
 private static Object transform(Object o,Map<String,String> values) {
  if(o instanceof String s){template(s);return values==null?s:render(s,values,MAX_BYTES);}
  if(o instanceof Map<?,?> m){var result=new LinkedHashMap<String,Object>();for(var e:m.entrySet()){String k=e.getKey().toString();if(k.contains("{{")||k.contains("}}"))throw invalid("Insert values in JSON string values only.");result.put(k,transform(e.getValue(),values));}return result;}
  if(o instanceof List<?> l)return l.stream().map(v->transform(v,values)).toList();return o;
 }
 private static void template(String s){if(s==null)throw invalid("A request value is missing.");String rest=TOKEN.matcher(s).replaceAll("");if(rest.contains("{{")||rest.contains("}}"))throw invalid("Choose a valid contact or flow value.");}
 private static String render(String s,Map<String,String> values,int max) {
  var matcher=TOKEN.matcher(s);var result=new StringBuilder();int at=0;
  while(matcher.find()){String value=values.get(matcher.group(1));if(value==null)throw invalid("A required request value is missing.");result.append(s,at,matcher.start()).append(value);at=matcher.end();if(result.length()>max)throw invalid("A request value is too long.");}
  result.append(s,at,s.length());if(result.length()>max)throw invalid("A request value is too long.");return result.toString();
 }
 private static List<Object> parts(String p){var result=new ArrayList<Object>();var m=PART.matcher(p);while(m.find())result.add(m.group(1)==null?Integer.valueOf(m.group(2)):m.group(1));return result;}
 private static IllegalArgumentException invalid(String message){return new IllegalArgumentException(message);}
}

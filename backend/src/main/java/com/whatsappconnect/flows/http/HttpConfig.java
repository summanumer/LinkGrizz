package com.whatsappconnect.flows.http;
import java.util.List;
/** Persisted author configuration; resolved request bytes are captured separately. */
public record HttpConfig(String method,String url,List<Header> headers,String bodyType,String body,boolean retry,
                         List<Mapping> mappings,String successNodeKey,String failureNodeKey) {
 public HttpConfig { headers=headers==null?List.of():List.copyOf(headers); mappings=mappings==null?List.of():List.copyOf(mappings); }
 @Override public String toString(){return "HttpConfig[method="+method+", request=[redacted]]";}
 public record Header(String name,String value) { @Override public String toString(){return "Header[name="+name+", value=[redacted]]";} }
 public record Mapping(String path,String target,String name) {}
}

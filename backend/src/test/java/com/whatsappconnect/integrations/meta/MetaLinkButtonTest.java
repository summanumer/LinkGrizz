package com.whatsappconnect.integrations.meta;
import java.net.*;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.*;
class MetaLinkButtonTest {
 @Test void sendsCtaUrlPayloadAndOmitsEmptyFooter()throws Exception{
  var body=new AtomicReference<String>();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.createContext("/",e->{body.set(new String(e.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));assertThat(e.getRequestURI().getPath()).isEqualTo("/v27.0/456/messages");assertThat(e.getRequestHeaders().getFirst("Authorization")).isEqualTo("Bearer fake-token");byte[] bytes="{\"messages\":[{\"id\":\"wamid.link\"}]}".getBytes(StandardCharsets.UTF_8);e.sendResponseHeaders(200,bytes.length);e.getResponseBody().write(bytes);e.close();});server.start();
  try(var http=HttpClient.newHttpClient()){
   var client=new MetaGraphClient(http,URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/v27.0/"),"123","fake-secret");assertThat(client.sendLinkButton("fake-token","456","923001111111","Check our site","Open link","https://example.com/orders","Order123")).isEqualTo("wamid.link");var json=JsonMapper.builder().build();var payload=json.readTree(body.get());assertThat(payload.path("type").asString()).isEqualTo("interactive");var interactive=payload.path("interactive");assertThat(interactive.path("type").asString()).isEqualTo("cta_url");assertThat(interactive.path("body").path("text").asString()).isEqualTo("Check our site");assertThat(interactive.path("action").path("name").asString()).isEqualTo("cta_url");assertThat(interactive.path("action").path("parameters").path("display_text").asString()).isEqualTo("Open link");assertThat(interactive.path("action").path("parameters").path("url").asString()).isEqualTo("https://example.com/orders");assertThat(interactive.path("footer").path("text").asString()).isEqualTo("Order123");
   client.sendLinkButton("fake-token","456","923001111111","Hi","Open link","https://example.com","");assertThat(json.readTree(body.get()).path("interactive").has("footer")).isFalse();
   assertThatThrownBy(()->client.sendLinkButton("fake-token","456","923001111111","Hi","x".repeat(21),"https://example.com","")).isInstanceOf(RuntimeException.class);
   assertThatThrownBy(()->client.sendLinkButton("fake-token","456","923001111111","Hi","Open","https://example.com","x".repeat(61))).isInstanceOf(RuntimeException.class);
   assertThatThrownBy(()->client.sendLinkButton("fake-token","456","923001111111","Hi","Open","javascript:alert(1)","")).isInstanceOf(RuntimeException.class);
  }finally{server.stop(0);}
 }
}

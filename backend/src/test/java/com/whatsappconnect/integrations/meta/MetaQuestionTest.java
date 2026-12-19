package com.whatsappconnect.integrations.meta;
import java.net.*;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.*;
class MetaQuestionTest {
 @Test void sendsStableListOptionsAndPlainTypedQuestion()throws Exception{
  var body=new AtomicReference<String>();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.createContext("/",e->{body.set(new String(e.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));byte[] bytes="{\"messages\":[{\"id\":\"wamid.question\"}]}".getBytes(StandardCharsets.UTF_8);e.sendResponseHeaders(200,bytes.length);e.getResponseBody().write(bytes);e.close();});server.start();
  try(var http=HttpClient.newHttpClient()){var client=new MetaGraphClient(http,URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/v27.0/"),"123","fake-secret");assertThat(client.sendQuestion("fake-token","456","923001111111","Choose",List.of("Yes","No"))).isEqualTo("wamid.question");var json=JsonMapper.builder().build();var payload=json.readTree(body.get());assertThat(payload.path("type").asString()).isEqualTo("interactive");var interactive=payload.path("interactive");assertThat(interactive.path("type").asString()).isEqualTo("list");assertThat(interactive.path("body").path("text").asString()).isEqualTo("Choose");var rows=interactive.path("action").path("sections").path(0).path("rows");assertThat(rows.size()).isEqualTo(2);assertThat(rows.path(1).path("id").asString()).isEqualTo("option_1");assertThat(rows.path(1).path("title").asString()).isEqualTo("No");client.sendQuestion("fake-token","456","923001111111","Email?",List.of());assertThat(json.readTree(body.get()).path("type").asString()).isEqualTo("text");assertThatThrownBy(()->client.sendQuestion("fake-token","456","923001111111","Choose",List.of("x".repeat(25)))).isInstanceOf(RuntimeException.class);
  }finally{server.stop(0);}
 }
}

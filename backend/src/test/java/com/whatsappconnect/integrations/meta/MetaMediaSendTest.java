package com.whatsappconnect.integrations.meta;

import java.net.*;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.*;

class MetaMediaSendTest {
 @TempDir Path directory;
 @Test void uploadsMultipartAndSendsEveryMediaKindWithCorrectPayload()throws Exception{
  var requests=new ArrayList<String>();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/",exchange->{String body=new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8);requests.add(body);assertThat(exchange.getRequestHeaders().getFirst("Authorization")).isEqualTo("Bearer fake-token");byte[] reply=(exchange.getRequestURI().getPath().endsWith("/media")?"{\"id\":\"999\"}":"{\"messages\":[{\"id\":\"wamid.media\"}]}").getBytes(StandardCharsets.UTF_8);exchange.sendResponseHeaders(200,reply.length);exchange.getResponseBody().write(reply);exchange.close();});server.start();
  try(var http=HttpClient.newHttpClient()){
   var client=new MetaGraphClient(http,URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/v27.0/"),"123","fake-secret");var file=directory.resolve("upload.pdf");Files.writeString(file,"%PDF-1.7\nfixture");assertThat(client.uploadMedia("fake-token","456",file,"application/pdf")).isEqualTo("999");assertThat(requests.getFirst()).contains("name=\"messaging_product\"","whatsapp","application/pdf","%PDF-1.7");
   var json=JsonMapper.builder().build();for(String type:List.of("image","video","audio","document")){assertThat(client.sendMedia("fake-token","456","923001111111",type,"https://example.com/asset",false,"Caption","invoice.pdf")).isEqualTo("wamid.media");var payload=json.readTree(requests.getLast());assertThat(payload.path("type").asString()).isEqualTo(type);assertThat(payload.path(type).path("link").asString()).isEqualTo("https://example.com/asset");assertThat(payload.path(type).has("caption")).isEqualTo(!type.equals("audio"));assertThat(payload.path(type).has("filename")).isEqualTo(type.equals("document"));}
   client.sendMedia("fake-token","456","923001111111","image","999",true,"","");assertThat(json.readTree(requests.getLast()).path("image").path("id").asString()).isEqualTo("999");assertThat(json.readTree(requests.getLast()).path("image").has("link")).isFalse();
  }finally{server.stop(0);}
 }
}

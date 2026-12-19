package com.whatsappconnect.integrations.meta;

import java.net.*;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.*;

class MetaTextSendTest {
    @Test void postsTextToTheSelectedPhoneAndChecksAcceptanceId() throws Exception {
        var body=new AtomicReference<String>();var authorization=new AtomicReference<String>();var path=new AtomicReference<String>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",exchange->{body.set(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));path.set(exchange.getRequestURI().getPath());byte[] response="{\"messages\":[{\"id\":\"wamid.accepted\"}]}".getBytes(StandardCharsets.UTF_8);exchange.sendResponseHeaders(200,response.length);exchange.getResponseBody().write(response);exchange.close();});server.start();
        try(var http=HttpClient.newHttpClient()){
            var client=new MetaGraphClient(http,URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/v27.0/"),"123","fake-secret");
            assertThat(client.sendText("fake-token","456","923001111111","Hello")).isEqualTo("wamid.accepted");
            assertThat(path.get()).isEqualTo("/v27.0/456/messages");assertThat(authorization.get()).isEqualTo("Bearer fake-token");
            var payload=JsonMapper.builder().build().readTree(body.get());assertThat(payload.path("messaging_product").asString()).isEqualTo("whatsapp");assertThat(payload.path("to").asString()).isEqualTo("923001111111");assertThat(payload.path("type").asString()).isEqualTo("text");assertThat(payload.path("text").path("body").asString()).isEqualTo("Hello");
        }finally{server.stop(0);}
    }
}

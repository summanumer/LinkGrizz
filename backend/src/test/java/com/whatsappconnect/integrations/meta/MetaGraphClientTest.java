package com.whatsappconnect.integrations.meta;

import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class MetaGraphClientTest {
    @Test void rejectsInvalidAssetIdsBeforeConstructingAnyRequest() {
        var client = new MetaGraphClient(HttpClient.newHttpClient(), URI.create("http://127.0.0.1:1/v27.0/"), "123", "fake-secret");
        assertThatThrownBy(() -> client.inspect("fake-token", "https://evil.invalid", "789"))
            .isInstanceOf(com.whatsappconnect.channels.ChannelFailure.class)
            .satisfies(error -> assertThat(((com.whatsappconnect.channels.ChannelFailure)error).status()).isEqualTo(400));
    }
    @Test void validatesAppAndNumberWithSafePaginationAndSupportsExplicitActions() throws Exception {
        var server = HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
        var posts = new AtomicInteger();
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath(), query = exchange.getRequestURI().getQuery();
            String response;
            if (exchange.getRequestMethod().equals("POST")) {
                posts.incrementAndGet();
                assertThat(exchange.getRequestHeaders().getFirst("Authorization")).isEqualTo("Bearer fake-token");
                response = "{\"success\":true}";
            } else if (path.endsWith("debug_token")) {
                assertThat(exchange.getRequestHeaders().getFirst("Authorization")).isEqualTo("Bearer 123|fake-secret");
                response = "{\"data\":{\"app_id\":\"123\",\"is_valid\":true}}";
            } else if (path.endsWith("phone_numbers")) {
                response = query != null && query.contains("after=") ? "{\"data\":[{\"id\":\"456\"}]}"
                    : "{\"data\":[{\"id\":\"999\"}],\"paging\":{\"cursors\":{\"after\":\"second\"},\"next\":\"https://evil.invalid/steal\"}}";
            } else if (path.endsWith("subscribed_apps")) response = "{\"data\":[{\"whatsapp_business_api_data\":{\"id\":\"123\"}}]}";
            else if (path.endsWith("/123")) response = "{\"id\":\"123\"}";
            else response = "{\"id\":\"456\",\"display_phone_number\":\"+1 555 123\",\"verified_name\":\"Test Business\"}";
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });
        server.start();
        try {
            var meta = new MetaGraphClient(HttpClient.newHttpClient(),URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/v27.0/"),"123","fake-secret");
            meta.validateApp();
            var result = meta.inspect("fake-token","456","789");
            assertThat(result.displayAddress()).isEqualTo("+1 555 123");
            assertThat(result.subscribed()).isTrue();
            meta.subscribe("fake-token","789");meta.register("fake-token","456","123456");
            assertThat(posts.get()).isEqualTo(2);
        } finally {server.stop(0);}
    }
    @Test void rejectsDifferentAppAndNeverExposesProviderErrorContent() throws Exception {
        var server = HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
        var mode = new AtomicInteger();
        server.createContext("/", exchange -> {
            byte[] bytes = (mode.get()==0?"{\"data\":{\"app_id\":\"different\",\"is_valid\":true}}":"{\"error\":{\"message\":\"fake-token fake-secret\"}}").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(mode.get()==0?200:400,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var meta = new MetaGraphClient(HttpClient.newHttpClient(),URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/v27.0/"),"123","fake-secret");
            assertThatThrownBy(() -> meta.inspect("fake-token","456","789")).hasMessageNotContaining("fake-token").hasMessageNotContaining("fake-secret");
            mode.set(1);
            assertThatThrownBy(() -> meta.inspect("fake-token","456","789")).hasMessageNotContaining("fake-token").hasMessageNotContaining("fake-secret");
        } finally {server.stop(0);}
    }
}

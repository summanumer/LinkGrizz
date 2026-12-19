package com.whatsappconnect.integrations.meta;

import java.nio.charset.StandardCharsets;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class WebhookSignatureTest {
    @Test void verifiesExactBytesAndFailsClosedForMissingMalformedOrWrongSecret() throws Exception {
        byte[] bytes="{\"text\": \"hello\"}".getBytes(StandardCharsets.UTF_8);
        var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec("fake-secret".getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
        String signature="sha256="+HexFormat.of().formatHex(mac.doFinal(bytes));
        assertThat(WebhookSignature.valid(bytes,signature,"fake-secret")).isTrue();
        assertThat(WebhookSignature.valid("{}".getBytes(StandardCharsets.UTF_8),signature,"fake-secret")).isFalse();
        assertThat(WebhookSignature.valid(bytes,signature,"wrong")).isFalse();
        assertThat(WebhookSignature.valid(bytes,null,"fake-secret")).isFalse();
        assertThat(WebhookSignature.valid(bytes,"sha256=invalid","fake-secret")).isFalse();
    }
}

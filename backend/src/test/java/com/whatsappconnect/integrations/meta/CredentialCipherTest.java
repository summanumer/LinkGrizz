package com.whatsappconnect.integrations.meta;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class CredentialCipherTest {
    @Test void roundTripUsesFreshNonceAndBindsWorkspaceAndChannel() {
        var cipher = new CredentialCipher("ab".repeat(32));
        UUID account = UUID.randomUUID(), channel = UUID.randomUUID();
        String value = cipher.encrypt(account, channel, "fake-token");
        assertThat(value).doesNotContain("fake-token");
        assertThat(cipher.decrypt(account, channel, value)).isEqualTo("fake-token");
        assertThat(cipher.encrypt(account, channel, "fake-token")).isNotEqualTo(value);
        assertThatThrownBy(() -> cipher.decrypt(UUID.randomUUID(), channel, value)).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> cipher.decrypt(account, UUID.randomUUID(), value)).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> cipher.decrypt(account, channel, value.substring(0, value.length()-5)+"XXXXX")).isInstanceOf(RuntimeException.class);
    }
    @Test void missingKeyIsUnavailableAndMalformedKeysFailClosed() {
        assertThat(new CredentialCipher("").ready()).isFalse();
        assertThatThrownBy(() -> new CredentialCipher("invalid")).isInstanceOf(IllegalArgumentException.class);
    }
}

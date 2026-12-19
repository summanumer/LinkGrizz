package com.whatsappconnect.dashboard;

import java.time.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class DashboardServiceTest {
    private final DashboardService service = new DashboardService(
            Clock.fixed(Instant.parse("2026-11-14T00:30:00Z"), ZoneOffset.UTC));

    @Test void usesRequestedZoneAtMidnightBoundary() {
        assertThat(service.home("Owner", "UTC").currentDate()).isEqualTo(LocalDate.of(2026, 11, 14));
        assertThat(service.home("Owner", "America/Los_Angeles").currentDate()).isEqualTo(LocalDate.of(2026, 11, 13));
        assertThat(service.home("Owner", "Asia/Karachi").displayName()).isEqualTo("Owner");
    }

    @Test void rejectsUnknownAndOversizedZones() {
        assertThatThrownBy(() -> service.home("Owner", "Unknown/Zone")).isInstanceOf(DateTimeException.class);
        assertThatThrownBy(() -> service.home("Owner", "a".repeat(81))).isInstanceOf(DateTimeException.class);
    }
}

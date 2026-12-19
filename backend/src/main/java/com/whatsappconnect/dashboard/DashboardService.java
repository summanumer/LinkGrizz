package com.whatsappconnect.dashboard;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;

/** Home use case. Add future dashboard use cases here without coupling them to HTTP. */
public final class DashboardService {
    private final Clock clock;

    public DashboardService(Clock clock) {
        this.clock = Objects.requireNonNull(clock);
    }

    public HomeResponse home(String displayName, String timeZone) {
        if (timeZone == null || timeZone.length() > 80) {
            throw new DateTimeException("Invalid time zone");
        }
        ZoneId zone = ZoneId.of(timeZone);
        return new HomeResponse(displayName, LocalDate.now(clock.withZone(zone)), zone.getId());
    }
}

package com.whatsappconnect.dashboard;

import java.time.LocalDate;

/** Small presentation contract; identity is selected by Java's authenticated session. */
public record HomeResponse(String displayName, LocalDate currentDate, String timeZone) {}

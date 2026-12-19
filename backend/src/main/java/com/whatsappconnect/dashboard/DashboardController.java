package com.whatsappconnect.dashboard;

import java.time.DateTimeException;
import java.util.Map;
import com.whatsappconnect.auth.SessionService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("database")
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final DashboardService dashboard;

    public DashboardController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping("/home")
    public ResponseEntity<HomeResponse> home(
            @RequestAttribute("WC_AUTH_VIEW") SessionService.View identity,
            @RequestParam(defaultValue = "UTC") String timeZone) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(dashboard.home(identity.user().name(), timeZone));
    }

    @ExceptionHandler(DateTimeException.class)
    ResponseEntity<Map<String, String>> invalidTimeZone() {
        return ResponseEntity.badRequest().cacheControl(CacheControl.noStore())
                .body(Map.of("error", "Choose a valid time zone."));
    }
}

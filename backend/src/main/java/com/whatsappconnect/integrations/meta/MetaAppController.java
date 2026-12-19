package com.whatsappconnect.integrations.meta;

import java.util.Map;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.whatsappconnect.auth.SessionService;

@RestController @Profile("database") @RequestMapping("/api/workspace/meta-app")
public class MetaAppController {
    private final MetaAppService apps;
    public MetaAppController(MetaAppService apps){this.apps=apps;}
    public record Save(@NotBlank @Pattern(regexp="[0-9]{1,40}") String appId,@Size(max=4096) @Pattern(regexp="\\S*") String appSecret,
                       @Size(max=300) String publicBaseUrl,@NotNull @Min(-1) Long expectedRevision) {
        @Override public String toString(){return "Save[REDACTED]";}
    }
    @GetMapping public ResponseEntity<MetaAppService.View> get(@RequestAttribute("WC_AUTH_VIEW") SessionService.View user){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(apps.get(user.user().id()));}
    @PutMapping public ResponseEntity<MetaAppService.View> save(@RequestAttribute("WC_AUTH_VIEW") SessionService.View user,@Valid @RequestBody Save input){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(apps.save(user.user().id(),input.appId(),input.appSecret(),input.publicBaseUrl(),input.expectedRevision()));}
    @PostMapping("/test") public ResponseEntity<?> test(@RequestAttribute("WC_AUTH_VIEW") SessionService.View user){apps.test(user.user().id());return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("success",true));}
}

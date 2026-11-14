package com.whatsappconnect.auth;
import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import jakarta.servlet.http.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController @Profile("database") @RequestMapping("/api/auth")
public class RecoveryController {
    private final RecoveryService recovery;
    public RecoveryController(RecoveryService recovery){this.recovery=recovery;}
    public record ResetRequest(@NotBlank @Email @Size(max=254) String email,@Size(max=500) String redirectTo) {}
    public record Token(@NotBlank @Size(max=128) String token) { @Override public String toString(){return "Token[REDACTED]";} }
    public record Reset(@NotBlank @Size(max=128) String token,@NotNull @Size(min=8,max=72) String newPassword) {
        @Override public String toString(){return "Reset[REDACTED]";}
    }
    public record Change(@NotNull @Size(max=72) String currentPassword,@NotNull @Size(min=8,max=72) String newPassword) {
        @Override public String toString(){return "Change[REDACTED]";}
    }
    private UUID user(HttpServletRequest request){return ((SessionService.View)request.getAttribute("WC_AUTH_VIEW")).user().id();}
    private ResponseEntity<Map<String,Object>> success(){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("success",true));}
    private void invalidate(HttpServletRequest request){var session=request.getSession(false);if(session!=null)session.invalidate();}
    @PostMapping("/request-password-reset") public ResponseEntity<Map<String,Object>> request(@Valid @RequestBody ResetRequest input){
        recovery.requestReset(input.email(),input.redirectTo());return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("message","If an account exists, password-reset instructions are available by email."));
    }
    @PostMapping("/reset-password") public ResponseEntity<Map<String,Object>> reset(@Valid @RequestBody Reset input,HttpServletRequest request){recovery.reset(input.token(),input.newPassword());invalidate(request);return success();}
    @PostMapping("/send-verification-email") public ResponseEntity<Map<String,Object>> send(HttpServletRequest request){recovery.requestVerification(user(request));return success();}
    @PostMapping("/verify-email") public ResponseEntity<Map<String,Object>> verify(@Valid @RequestBody Token input){recovery.verify(input.token());return success();}
    @PostMapping("/change-password") public ResponseEntity<Map<String,Object>> change(@Valid @RequestBody Change input,HttpServletRequest request){recovery.changePassword(user(request),input.currentPassword(),input.newPassword());invalidate(request);return success();}
    @PostMapping("/revoke-sessions") public ResponseEntity<Map<String,Object>> revoke(HttpServletRequest request){recovery.revoke(user(request));invalidate(request);return success();}
}

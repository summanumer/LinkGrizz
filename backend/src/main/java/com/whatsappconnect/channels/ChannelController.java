package com.whatsappconnect.channels;

import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.whatsappconnect.auth.SessionService;

@RestController @Profile("database") @RequestMapping("/api/workspace/channels")
public class ChannelController {
    private final ChannelService service;
    public ChannelController(ChannelService service){this.service=service;}
    public record Manual(@NotBlank @Size(max=100) String name,
        @NotBlank @Pattern(regexp="[0-9]{1,40}") String phoneNumberId,
        @NotBlank @Pattern(regexp="[0-9]{1,40}") String wabaId,
        @NotBlank @Size(max=8192) @Pattern(regexp="\\S+") String accessToken) {
        @Override public String toString(){return "Manual[REDACTED]";}
    }
    public record Revision(@NotNull @PositiveOrZero Long expectedRevision) {}
    public record Patch(@NotNull @PositiveOrZero Long expectedRevision,@NotBlank @Size(max=100) String name,
                        @Size(min=1,max=8192) @Pattern(regexp="\\S+") String accessToken) {
        @Override public String toString(){return "Patch[REDACTED]";}
    }
    public record Registration(@NotNull @PositiveOrZero Long expectedRevision,@NotNull @Pattern(regexp="[0-9]{6}") String pin) {
        @Override public String toString(){return "Registration[REDACTED]";}
    }
    private UUID user(SessionService.View view){return view.user().id();}
    private <T> ResponseEntity<T> ok(T body){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);}
    @GetMapping public ResponseEntity<ChannelService.Listing> list(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view){return ok(service.list(user(view)));}
    @PostMapping("/whatsapp/manual") public ResponseEntity<ChannelRepository.Channel> create(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@Valid @RequestBody Manual input) {
        return ResponseEntity.status(201).cacheControl(CacheControl.noStore()).body(service.create(user(view),input.name(),input.phoneNumberId(),input.wabaId(),input.accessToken()));
    }
    @PatchMapping("/{id}") public ResponseEntity<ChannelRepository.Channel> patch(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@PathVariable UUID id,@Valid @RequestBody Patch input){return ok(service.patch(user(view),id,input.expectedRevision(),input.name(),input.accessToken()));}
    @PostMapping("/{id}/test") public ResponseEntity<ChannelRepository.Channel> test(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@PathVariable UUID id,@Valid @RequestBody Revision input){return ok(service.inspect(user(view),id,input.expectedRevision(),"test",null));}
    @PostMapping("/{id}/subscribe") public ResponseEntity<ChannelRepository.Channel> subscribe(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@PathVariable UUID id,@Valid @RequestBody Revision input){return ok(service.inspect(user(view),id,input.expectedRevision(),"subscribe",null));}
    @PostMapping("/{id}/register") public ResponseEntity<ChannelRepository.Channel> register(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@PathVariable UUID id,@Valid @RequestBody Registration input){return ok(service.inspect(user(view),id,input.expectedRevision(),"register",input.pin()));}
    @PostMapping("/{id}/reconnect") public ResponseEntity<ChannelRepository.Channel> reconnect(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@PathVariable UUID id,@Valid @RequestBody Revision input){return ok(service.inspect(user(view),id,input.expectedRevision(),"reconnect",null));}
    @PostMapping("/{id}/disconnect") public ResponseEntity<ChannelRepository.Channel> disconnect(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@PathVariable UUID id,@Valid @RequestBody Revision input){return ok(service.disconnect(user(view),id,input.expectedRevision()));}
}

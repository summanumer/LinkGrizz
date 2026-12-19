package com.whatsappconnect.flows;

import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.whatsappconnect.auth.SessionService;
import com.whatsappconnect.flows.FlowGraph.Node;

@RestController @Profile("database") @RequestMapping("/api/workspace/flows")
public class FlowController {
    private final FlowService service;
    public FlowController(FlowService service){this.service=service;}
    public record Create(@NotBlank @Size(max=100) String name,@NotEmpty @Size(max=50) List<@NotNull UUID> channelIds) {}
    public record Update(@NotBlank @Size(max=100) String name,@Size(max=1000) String description,
        @NotNull @Pattern(regexp="manual|keyword|first_inbound_message") String triggerType,
        @NotNull @Size(max=30) List<@NotBlank @Size(max=100) String> keywords,
        @Size(max=50) List<@NotNull @Size(max=4096) String> messages,
        @NotNull @PositiveOrZero Long expectedRevision,
        @Size(max=50) List<@NotNull UUID> channelIds,
        @Size(max=52) List<@NotNull @Valid Node> nodes,
        @Pattern(regexp="has_word|exact|contains") String matchMode) {}
    public record Revision(@NotNull @PositiveOrZero Long expectedRevision) {}
    private <T> ResponseEntity<T> ok(T value){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(value);}
    @GetMapping public ResponseEntity<FlowService.Listing> list(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view){return ok(service.list(view.user().id()));}
    @GetMapping("/{id}") public ResponseEntity<FlowRepository.Draft> get(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@PathVariable UUID id){return ok(service.get(view.user().id(),id));}
    @PostMapping public ResponseEntity<FlowRepository.Draft> create(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@Valid @RequestBody Create input){return ResponseEntity.status(201).cacheControl(CacheControl.noStore()).body(service.create(view.user().id(),input.name(),input.channelIds()));}
    @PutMapping("/{id}") public ResponseEntity<FlowRepository.Draft> save(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@PathVariable UUID id,@Valid @RequestBody Update input){return ok(service.save(view.user().id(),id,input));}
    @PostMapping("/{id}/activate") public ResponseEntity<FlowRepository.Draft> activate(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@PathVariable UUID id,@Valid @RequestBody Revision input){return ok(service.status(view.user().id(),id,input.expectedRevision(),true));}
    @PostMapping("/{id}/pause") public ResponseEntity<FlowRepository.Draft> pause(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@PathVariable UUID id,@Valid @RequestBody Revision input){return ok(service.status(view.user().id(),id,input.expectedRevision(),false));}
}

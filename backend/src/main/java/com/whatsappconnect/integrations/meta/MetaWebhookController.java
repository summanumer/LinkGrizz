package com.whatsappconnect.integrations.meta;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.whatsappconnect.channels.ChannelFailure;

@RestController @Profile("database") @RequestMapping("/api/integrations/meta/webhook")
public class MetaWebhookController {
    private final MetaWebhookService webhooks;
    public MetaWebhookController(MetaWebhookService webhooks){this.webhooks=webhooks;}
    @GetMapping("/{id}") public ResponseEntity<String> verify(@PathVariable UUID id,@RequestParam(name="hub.mode",required=false) String mode,
        @RequestParam(name="hub.verify_token",required=false) String verify,@RequestParam(name="hub.challenge",required=false) String challenge) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.TEXT_PLAIN).body(webhooks.challenge(id,mode,verify,challenge));
    }
    @PostMapping("/{id}") public ResponseEntity<?> receive(@PathVariable UUID id,HttpServletRequest request) throws IOException {
        byte[] raw=request.getInputStream().readNBytes(262145);
        if(raw.length>262144)throw new ChannelFailure(413,"Webhook payload exceeds the supported size.");
        webhooks.receive(id,raw,request.getHeader("X-Hub-Signature-256"));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("received",true));
    }
}

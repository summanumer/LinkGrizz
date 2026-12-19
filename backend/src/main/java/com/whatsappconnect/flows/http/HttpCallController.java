package com.whatsappconnect.flows.http;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.whatsappconnect.auth.SessionService;
@RestController @Profile("database") @RequestMapping("/api/workspace/flows/{flow}/http")
public class HttpCallController {
 private final HttpCallService service;public HttpCallController(HttpCallService service){this.service=service;}
 private ResponseEntity<?> response(int status,Object body){return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(body);}
 @PostMapping("/test")public ResponseEntity<?> test(@RequestAttribute("WC_AUTH_VIEW")SessionService.View view,@PathVariable UUID flow,@RequestBody HttpCallService.TestInput input){return response(201,service.test(view.user().id(),flow,input));}
 @PostMapping("/reveal")public ResponseEntity<?> reveal(@RequestAttribute("WC_AUTH_VIEW")SessionService.View view,@PathVariable UUID flow,@RequestBody HttpCallService.RevealInput input){return response(200,service.reveal(view.user().id(),flow,input));}
 @GetMapping("/calls")public ResponseEntity<?> list(@RequestAttribute("WC_AUTH_VIEW")SessionService.View view,@PathVariable UUID flow,@RequestParam(required=false)String nodeKey,@RequestParam(required=false)UUID cursor){return response(200,service.list(view.user().id(),flow,nodeKey,cursor));}
 @GetMapping("/calls/{call}")public ResponseEntity<?> get(@RequestAttribute("WC_AUTH_VIEW")SessionService.View view,@PathVariable UUID flow,@PathVariable UUID call){return response(200,service.get(view.user().id(),flow,call));}
}
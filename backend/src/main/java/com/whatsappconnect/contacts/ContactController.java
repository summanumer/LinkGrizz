package com.whatsappconnect.contacts;

import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.whatsappconnect.auth.SessionService;

@RestController @Profile("database") @RequestMapping("/api/workspace")
public class ContactController {
 private final ContactService service;
 public ContactController(ContactService service){this.service=service;}
 public record FieldInput(@NotBlank @Size(max=100) String name,@NotNull @Pattern(regexp="[a-z][a-z0-9_]{0,63}") String key,@NotNull @Pattern(regexp="text|number|date|dropdown") String type,@Size(max=1000) String description,@Size(max=100) List<@NotBlank @Size(max=200) String> options){}
 public record ContactInput(@NotBlank @Size(max=40) String phone,@NotNull @Size(max=100) String firstName,@NotNull @Size(max=100) String lastName,@NotNull @Email @Size(max=254) String email,@NotNull @Size(max=100) String country,@NotNull @Size(max=100) Map<@NotBlank @Size(max=64) String,@NotNull @Size(max=4096) String> values){}
 private <T> ResponseEntity<T> response(int status,T body){return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(body);}
 @GetMapping("/contact-fields") public ResponseEntity<?> fields(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view){return response(200,service.fields(view.user().id()));}
 @PostMapping("/contact-fields") public ResponseEntity<?> field(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@Valid @RequestBody FieldInput input){return response(201,service.createField(view.user().id(),input));}
 @GetMapping("/variables") public ResponseEntity<?> variables(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view){return response(200,Map.of("variables",service.variables(view.user().id())));}
 @GetMapping("/contacts") public ResponseEntity<?> list(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@RequestParam(defaultValue="") @Size(max=100) String q){return response(200,Map.of("contacts",service.list(view.user().id(),q)));}
 @GetMapping("/contacts/{id}") public ResponseEntity<?> get(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@PathVariable UUID id){return response(200,service.get(view.user().id(),id));}
 @PostMapping("/contacts") public ResponseEntity<?> create(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@Valid @RequestBody ContactInput input){return response(201,service.save(view.user().id(),UUID.randomUUID(),input,true));}
 @PutMapping("/contacts/{id}") public ResponseEntity<?> update(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@PathVariable UUID id,@Valid @RequestBody ContactInput input){return response(200,service.save(view.user().id(),id,input,false));}
}

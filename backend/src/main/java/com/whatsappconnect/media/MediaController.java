package com.whatsappconnect.media;

import java.util.*;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.whatsappconnect.auth.SessionService;

@RestController @Profile("database") @RequestMapping("/api/workspace/media")
public class MediaController {
 private final MediaService service;
 public MediaController(MediaService service){this.service=service;}
 @GetMapping public ResponseEntity<?> list(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@RequestParam(defaultValue="") String type,@RequestParam(defaultValue="") String cursor){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.list(view.user().id(),type,cursor));}
 @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE) public ResponseEntity<?> upload(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@RequestParam String type,@RequestPart MultipartFile file){return ResponseEntity.status(201).cacheControl(CacheControl.noStore()).body(service.upload(view.user().id(),type,file));}
 @GetMapping("/{id}/content") public ResponseEntity<?> content(@RequestAttribute("WC_AUTH_VIEW") SessionService.View view,@PathVariable UUID id){var stored=service.get(view.user().id(),id);var resource=new FileSystemResource(stored.path());if(!resource.exists())throw new com.whatsappconnect.shared.WorkspaceFeatureFailure(404,"The stored file is unavailable.");return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Content-Type-Options","nosniff").header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(stored.asset().filename(),StandardCharsets.UTF_8).build().toString()).contentType(MediaType.parseMediaType(stored.asset().mimeType())).contentLength(stored.asset().byteSize()).body(resource);}
}

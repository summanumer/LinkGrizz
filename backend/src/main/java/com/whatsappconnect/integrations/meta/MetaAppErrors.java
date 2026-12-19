package com.whatsappconnect.integrations.meta;

import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.whatsappconnect.channels.ChannelFailure;
import com.whatsappconnect.database.AccountAccessDeniedException;

@RestControllerAdvice(assignableTypes={MetaAppController.class,MetaWebhookController.class})
public class MetaAppErrors {
    @ExceptionHandler(ChannelFailure.class) ResponseEntity<?> failure(ChannelFailure e){return error(e.status(),e.getMessage());}
    @ExceptionHandler(AccountAccessDeniedException.class) ResponseEntity<?> denied(){return error(403,"Only workspace owners and administrators can manage Meta app settings.");}
    @ExceptionHandler(org.springframework.dao.DuplicateKeyException.class) ResponseEntity<?> duplicate(){return error(409,"This Meta app is already assigned to a workspace, or settings changed. Reload and use the correct workspace app.");}
    @ExceptionHandler({org.springframework.web.bind.MethodArgumentNotValidException.class,org.springframework.http.converter.HttpMessageNotReadableException.class,org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class}) ResponseEntity<?> invalid(){return error(400,"Enter valid Meta app details and the current settings revision.");}
    @ExceptionHandler({org.springframework.dao.DataAccessException.class,org.springframework.transaction.TransactionException.class}) ResponseEntity<?> unavailable(){return error(503,"Unable to save Meta settings or webhook receipt. Try again later.");}
    private ResponseEntity<?> error(int status,String message){return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(Map.of("error",message));}
}

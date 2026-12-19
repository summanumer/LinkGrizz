package com.whatsappconnect.channels;

import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.whatsappconnect.database.AccountAccessDeniedException;

@RestControllerAdvice(assignableTypes=ChannelController.class)
public class ChannelErrors {
    @ExceptionHandler(ChannelFailure.class) ResponseEntity<?> failure(ChannelFailure error){return error(error.status(),error.getMessage());}
    @ExceptionHandler(AccountAccessDeniedException.class) ResponseEntity<?> denied(){return error(403,"Only workspace owners and administrators can manage channels.");}
    @ExceptionHandler(org.springframework.dao.DuplicateKeyException.class) ResponseEntity<?> duplicate(){return error(409,"This WhatsApp number is already connected to a channel.");}
    @ExceptionHandler({org.springframework.web.bind.MethodArgumentNotValidException.class,org.springframework.http.converter.HttpMessageNotReadableException.class,org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class})
    ResponseEntity<?> input(){return error(400,"Enter valid channel details, numeric Meta IDs and a current channel revision.");}
    @ExceptionHandler({org.springframework.dao.DataAccessException.class,org.springframework.transaction.TransactionException.class})
    ResponseEntity<?> database(){return error(503,"Unable to save channel changes. Reload and try again.");}
    private ResponseEntity<?> error(int status,String message){return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(Map.of("error",message));}
}

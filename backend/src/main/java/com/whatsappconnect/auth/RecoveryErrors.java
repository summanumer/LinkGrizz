package com.whatsappconnect.auth;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestControllerAdvice(assignableTypes=RecoveryController.class) @Profile("database")
public class RecoveryErrors {
    @ExceptionHandler(RecoveryService.WrongPassword.class) ResponseEntity<?> current(){return error(400,"Current password is incorrect.");}
    @ExceptionHandler(RecoveryService.InvalidLink.class) ResponseEntity<?> link(){return error(400,"This link is invalid or expired. Request a new one.");}
    @ExceptionHandler(SignupService.InvalidPassword.class) ResponseEntity<?> password(){return error(400,"Password must contain at least 8 characters and at most 72 UTF-8 bytes.");}
    @ExceptionHandler({org.springframework.web.bind.MethodArgumentNotValidException.class,org.springframework.http.converter.HttpMessageNotReadableException.class}) ResponseEntity<?> invalid(){return error(400,"Enter valid account details.");}
    @ExceptionHandler({RecoveryService.MailUnavailable.class,org.springframework.dao.DataAccessException.class,org.springframework.transaction.TransactionException.class}) ResponseEntity<?> unavailable(){return error(503,"Unable to complete this request. Try again shortly.");}
    private ResponseEntity<?> error(int status,String message){return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(Map.of("error",message));}
}

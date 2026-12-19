package com.whatsappconnect.shared;

import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.whatsappconnect.contacts.ContactController;
import com.whatsappconnect.media.MediaController;
import com.whatsappconnect.database.AccountAccessDeniedException;

@RestControllerAdvice(assignableTypes={ContactController.class,MediaController.class})
public class WorkspaceFeatureErrors {
 @ExceptionHandler(WorkspaceFeatureFailure.class) ResponseEntity<?> failure(WorkspaceFeatureFailure e){return error(e.status(),e.getMessage());}
 @ExceptionHandler(AccountAccessDeniedException.class) ResponseEntity<?> denied(){return error(403,"Your workspace role does not allow this change.");}
 @ExceptionHandler(org.springframework.dao.DuplicateKeyException.class) ResponseEntity<?> duplicate(){return error(409,"This Field ID or phone number already exists in this workspace.");}
 @ExceptionHandler({org.springframework.web.bind.MethodArgumentNotValidException.class,org.springframework.http.converter.HttpMessageNotReadableException.class,org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,org.springframework.web.bind.MissingServletRequestParameterException.class,org.springframework.web.multipart.support.MissingServletRequestPartException.class,jakarta.validation.ConstraintViolationException.class,org.springframework.web.method.annotation.HandlerMethodValidationException.class}) ResponseEntity<?> invalid(){return error(400,"Check the required fields, supported type and value lengths.");}
 @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class) ResponseEntity<?> large(){return error(413,"The file exceeds the upload limit.");}
 @ExceptionHandler({org.springframework.dao.DataAccessException.class,org.springframework.transaction.TransactionException.class}) ResponseEntity<?> database(){return error(503,"Workspace data is temporarily unavailable.");}
 private ResponseEntity<?> error(int status,String message){return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(Map.of("error",message));}
}

package com.whatsappconnect.flows;

import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.whatsappconnect.database.AccountAccessDeniedException;

@RestControllerAdvice(assignableTypes={FlowController.class,com.whatsappconnect.flows.http.HttpCallController.class,com.whatsappconnect.flows.http.HttpWorkspaceController.class})
public class FlowErrors {
    @ExceptionHandler(com.whatsappconnect.shared.WorkspaceFeatureFailure.class) ResponseEntity<?> feature(com.whatsappconnect.shared.WorkspaceFeatureFailure e){return error(e.status(),e.getMessage());}
    @ExceptionHandler(FlowFailure.class) ResponseEntity<?> failure(FlowFailure e){return error(e.status,e.getMessage());}
    @ExceptionHandler(AccountAccessDeniedException.class) ResponseEntity<?> denied(){return error(403,"You need an agent, administrator or owner role to edit flows.");}
    @ExceptionHandler({IllegalArgumentException.class,org.springframework.web.bind.MethodArgumentNotValidException.class,org.springframework.http.converter.HttpMessageNotReadableException.class,org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class})
    ResponseEntity<?> invalid(){return error(400,"Check the bot name, trigger, reply fields and supported length limits.");}
    @ExceptionHandler({org.springframework.dao.DataAccessException.class,org.springframework.transaction.TransactionException.class})
    ResponseEntity<?> database(){return error(503,"Unable to save the flow. Try again shortly.");}
    private ResponseEntity<?> error(int status,String message){return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(Map.of("error",message));}
}

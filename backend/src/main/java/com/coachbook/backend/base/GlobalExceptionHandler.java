package com.coachbook.backend.base;

import com.coachbook.backend.transaction.payment.WebhookException;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    static final String SERVER_ERROR = "We are having server's problem. Sorry for this inconvenience";

    public static final String ACCESS_DENIED = "You can only access your own data";

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ServiceException.class)
    public ResponseEntity<Map<String, Status>> handleService(ServiceException e) {
        return body(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, Status>> handleUnreadable(Exception e) {
        return body(HttpStatus.BAD_REQUEST, "Request body or parameter has the wrong format");
    }

    // Services check usage before deleting; this covers a row that became used in between.
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Status>> handleIntegrity(DataIntegrityViolationException e) {
        return body(HttpStatus.BAD_REQUEST, "This data is still used by other records");
    }

    @ExceptionHandler(WebhookException.class)
    public ResponseEntity<Map<String, Status>> handleWebhook(WebhookException e) {
        return body(HttpStatus.UNAUTHORIZED, e.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Status>> handleDenied(AccessDeniedException e) {
        return body(HttpStatus.FORBIDDEN, e.getMessage() == null ? ACCESS_DENIED : e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Status>> handleOther(Exception e) {
        log.error("Unhandled error", e);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, SERVER_ERROR);
    }

    // Wrapped like the getAll responses ({"status": {...}}) so every error has one shape
    private static ResponseEntity<Map<String, Status>> body(HttpStatus httpStatus, String message) {
        return ResponseEntity.status(httpStatus).body(Map.of("status", new Status(httpStatus.value(), message)));
    }
}

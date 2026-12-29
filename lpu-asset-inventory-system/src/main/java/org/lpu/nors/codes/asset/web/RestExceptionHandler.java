package org.lpu.nors.codes.asset.web;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import org.lpu.nors.codes.asset.common.ApiError;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class RestExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> status(ResponseStatusException ex, HttpServletRequest request) {
        int status = ex.getStatusCode().value();
        String reason = ex.getReason() != null ? ex.getReason() : "Request failed";
        return ResponseEntity.status(status).body(error(status, reason, request));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> invalid(MethodArgumentNotValidException ex, HttpServletRequest request) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(field -> field.getField() + " " + field.getDefaultMessage())
                .findFirst()
                .orElse("Request is invalid");
        return ResponseEntity.badRequest().body(error(HttpStatus.BAD_REQUEST.value(), message, request));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> unreadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
        return ResponseEntity.badRequest().body(error(
                HttpStatus.BAD_REQUEST.value(),
                "Request body is invalid",
                request
        ));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> denied(AccessDeniedException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(error(HttpStatus.FORBIDDEN.value(), "You do not have access to this operation", request));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> conflict(DataIntegrityViolationException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(error(HttpStatus.CONFLICT.value(), constraintMessage(ex), request));
    }

    private static String constraintMessage(DataIntegrityViolationException ex) {
        Throwable cause = ex.getMostSpecificCause();
        String raw = cause != null ? cause.getMessage() : null;
        if (raw == null) {
            return "The change conflicts with an inventory constraint";
        }
        String first = raw.lines().findFirst().orElse(raw);
        if (first.startsWith("ERROR: ")) {
            first = first.substring("ERROR: ".length());
        }
        if (first.contains("cannot") || first.contains("belong") || first.contains("duplicate key")) {
            if (first.contains("duplicate key")) {
                return "A record with that identifier already exists";
            }
            return first;
        }
        return "The change conflicts with an inventory constraint";
    }

    private static ApiError error(int status, String message, HttpServletRequest request) {
        HttpStatus resolved = HttpStatus.resolve(status);
        String phrase = resolved != null ? resolved.getReasonPhrase() : "Error";
        return new ApiError(Instant.now(), status, phrase, message, request.getRequestURI());
    }
}

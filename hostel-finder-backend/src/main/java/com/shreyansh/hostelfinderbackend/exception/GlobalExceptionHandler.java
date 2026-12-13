package com.shreyansh.hostelfinderbackend.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    // ── 404 Not Found ─────────────────────────────────────────────────────────

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleResourceNotFound(
            ResourceNotFoundException ex) {

        return build(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // ── 503 Service Unavailable (room operation rolled back, safe to retry) ───
    @ExceptionHandler(RoomStateException.class)
    public ResponseEntity<ErrorResponse> handleRoomState(RoomStateException ex) {
        return build(HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable",
                "The room operation could not be completed. Please retry.");
    }

    // ── 400 Bad Request (business rule violations) ────────────────────────────

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ErrorResponse> handleBadRequest(
            BadRequestException ex) {

        return build(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // ── 400 Bad Request (@Valid annotation failures) ──────────────────────────

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationErrors(
            MethodArgumentNotValidException ex) {

        // Collect all field-level errors into one readable message:
        // e.g. "email: Email must be a valid format; password: Password is required"
        String message = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));

        return build(HttpStatus.BAD_REQUEST, "Validation Failed", message);
    }

    // ── 400 Bad Request (fallback for unclassified RuntimeExceptions) ─────────
    // Catches any RuntimeException not already handled above.
    // Keeps existing behaviour for cases not yet migrated to typed exceptions.

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ErrorResponse> handleRuntimeException(
            RuntimeException ex) {

        return build(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // ── Builder helper ────────────────────────────────────────────────────────

    private ResponseEntity<ErrorResponse> build(HttpStatus status,
                                                String error,
                                                String message) {
        ErrorResponse body = new ErrorResponse(
                LocalDateTime.now(),
                status.value(),
                error,
                message
        );
        return ResponseEntity.status(status).body(body);
    }
}
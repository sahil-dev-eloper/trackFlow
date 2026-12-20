package com.trackflow.controller;

import com.trackflow.service.EventPublishException;
import com.trackflow.service.InvalidTransitionException;
import com.trackflow.service.OrderNotFoundException;
import java.time.Instant;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Translates domain, validation, and Kafka errors into consistent JSON responses.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return buildError(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiError> handleBadInput(Exception ex) {
        return buildError(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Invalid request payload or parameter format");
    }

    @ExceptionHandler(OrderNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(OrderNotFoundException ex) {
        return buildError(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", ex.getMessage());
    }

    @ExceptionHandler(InvalidTransitionException.class)
    public ResponseEntity<ApiError> handleConflict(InvalidTransitionException ex) {
        return buildError(HttpStatus.CONFLICT, "INVALID_TRANSITION", ex.getMessage());
    }

    @ExceptionHandler(EventPublishException.class)
    public ResponseEntity<ApiError> handleKafkaUnavailable(EventPublishException ex) {
        return buildError(HttpStatus.SERVICE_UNAVAILABLE, "KAFKA_UNAVAILABLE", ex.getMessage());
    }

    private ResponseEntity<ApiError> buildError(HttpStatus status, String error, String message) {
        return ResponseEntity.status(status).body(new ApiError(error, message, Instant.now()));
    }

    public record ApiError(String error, String message, Instant timestamp) {}
}

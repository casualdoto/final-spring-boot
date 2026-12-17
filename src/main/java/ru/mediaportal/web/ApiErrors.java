package ru.mediaportal.web;

import java.util.List;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import ru.mediaportal.content.ContentNotFound;
import ru.mediaportal.content.DuplicateEpisodeNumber;
import ru.mediaportal.redis.PopularityUnavailable;

@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> validation(MethodArgumentNotValidException ex) {
        List<ApiError.Violation> violations = ex.getBindingResult().getFieldErrors().stream()
                .map(this::violation)
                .toList();
        return error(HttpStatus.BAD_REQUEST, "Request validation failed", violations);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, HandlerMethodValidationException.class})
    ResponseEntity<ApiError> invalidParameter(Exception ex) {
        return error(HttpStatus.BAD_REQUEST, "Invalid request parameter", List.of());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> invalidBody(HttpMessageNotReadableException ex) {
        return error(HttpStatus.BAD_REQUEST, "Malformed or missing JSON body", List.of());
    }

    @ExceptionHandler(DuplicateEpisodeNumber.class)
    ResponseEntity<ApiError> duplicateEpisode(DuplicateEpisodeNumber ex) {
        return error(HttpStatus.BAD_REQUEST, "Request validation failed",
                List.of(new ApiError.Violation("episodes", ex.getMessage())));
    }

    @ExceptionHandler(ContentNotFound.class)
    ResponseEntity<ApiError> missing(ContentNotFound ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage(), List.of());
    }

    @ExceptionHandler(PopularityUnavailable.class)
    ResponseEntity<ApiError> unavailable(PopularityUnavailable ex) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), List.of());
    }

    private ApiError.Violation violation(FieldError error) {
        return new ApiError.Violation(error.getField(),
                Objects.toString(error.getDefaultMessage(), "invalid value"));
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String message, List<ApiError.Violation> violations) {
        return ResponseEntity.status(status).body(new ApiError(status.value(), message, violations));
    }
}

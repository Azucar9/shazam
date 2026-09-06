package com.shzm.common.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.net.URI;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final String TYPE_BASE_URI = "https://api.shzm.com/errors/";

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleResourceNotFoundException(ResourceNotFoundException ex) {
        log.warn("Resource not found: {}", ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Resource Not Found");
        problem.setType(URI.create(TYPE_BASE_URI + "not-found"));
        enrichWithCommonMetadata(problem, "RESOURCE_NOT_FOUND");
        return problem;
    }

    @ExceptionHandler(InvalidAudioException.class)
    public ProblemDetail handleInvalidAudioException(InvalidAudioException ex) {
        log.warn("Invalid audio uploaded: {}", ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Invalid Audio");
        problem.setType(URI.create(TYPE_BASE_URI + "invalid-audio"));
        enrichWithCommonMetadata(problem, "INVALID_AUDIO");
        return problem;
    }

    @ExceptionHandler(AudioTooShortException.class)
    public ProblemDetail handleAudioTooShortException(AudioTooShortException ex) {
        log.warn("Audio too short: {}", ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
        problem.setTitle("Audio Too Short");
        problem.setType(URI.create(TYPE_BASE_URI + "audio-too-short"));
        enrichWithCommonMetadata(problem, "AUDIO_TOO_SHORT");
        return problem;
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ProblemDetail handleRateLimitExceededException(RateLimitExceededException ex) {
        log.warn("Rate limit exceeded: {}", ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        problem.setTitle("Too Many Requests");
        problem.setType(URI.create(TYPE_BASE_URI + "rate-limit-exceeded"));
        enrichWithCommonMetadata(problem, "RATE_LIMIT_EXCEEDED");
        return problem;
    }

    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleAuthenticationException(AuthenticationException ex) {
        log.warn("Authentication failed: {}", ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
        problem.setTitle("Unauthorized");
        problem.setType(URI.create(TYPE_BASE_URI + "unauthorized"));
        enrichWithCommonMetadata(problem, "UNAUTHORIZED");
        return problem;
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDeniedException(AccessDeniedException ex) {
        log.warn("Access denied: {}", ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "You do not have permission to perform this action.");
        problem.setTitle("Forbidden");
        problem.setType(URI.create(TYPE_BASE_URI + "forbidden"));
        enrichWithCommonMetadata(problem, "FORBIDDEN");
        return problem;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex) {
        log.warn("File upload exceeded maximum permitted size: {}", ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.PAYLOAD_TOO_LARGE, "Uploaded file exceeds maximum permitted size.");
        problem.setTitle("Payload Too Large");
        problem.setType(URI.create(TYPE_BASE_URI + "payload-too-large"));
        enrichWithCommonMetadata(problem, "PAYLOAD_TOO_LARGE");
        return problem;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidationExceptions(MethodArgumentNotValidException ex) {
        Map<String, String> fieldErrors = new HashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.put(error.getField(), error.getDefaultMessage());
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed for one or more fields.");
        problem.setTitle("Bad Request");
        problem.setType(URI.create(TYPE_BASE_URI + "validation-error"));
        problem.setProperty("fieldErrors", fieldErrors);
        enrichWithCommonMetadata(problem, "VALIDATION_FAILED");
        return problem;
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGeneralException(Exception ex) {
        log.error("Unhandled server error encountered: {}", ex.getMessage(), ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected internal error occurred. Please try again later."
        );
        problem.setTitle("Internal Server Error");
        problem.setType(URI.create(TYPE_BASE_URI + "internal-error"));
        enrichWithCommonMetadata(problem, "INTERNAL_SERVER_ERROR");
        return problem;
    }

    private void enrichWithCommonMetadata(ProblemDetail problem, String errorCode) {
        String traceId = MDC.get("traceId");
        if (traceId != null && !traceId.isBlank()) {
            problem.setProperty("traceId", traceId);
        }
        problem.setProperty("code", errorCode);
        problem.setProperty("timestamp", Instant.now().toString());
    }
}

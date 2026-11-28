package com.ejudiciary.common.exception;

import java.util.List;

import org.springframework.http.HttpStatus;

/**
 * Base class for expected, client-facing failures. Services throw a subclass;
 * GlobalExceptionHandler turns it into the standard ApiError JSON with the matching status.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final List<String> details;

    public ApiException(HttpStatus status, String message) {
        this(status, message, List.of());
    }

    public ApiException(HttpStatus status, String message, List<String> details) {
        super(message);
        this.status = status;
        this.details = details == null ? List.of() : List.copyOf(details);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public List<String> getDetails() {
        return details;
    }
}

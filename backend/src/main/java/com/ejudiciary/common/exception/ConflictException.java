package com.ejudiciary.common.exception;

import java.util.List;

import org.springframework.http.HttpStatus;

/** 409: business conflict such as double-booking or an invalid status transition. */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, message);
    }

    public ConflictException(String message, List<String> details) {
        super(HttpStatus.CONFLICT, message, details);
    }
}

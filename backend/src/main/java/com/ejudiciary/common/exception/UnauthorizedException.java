package com.ejudiciary.common.exception;

import java.util.List;

import org.springframework.http.HttpStatus;

/** 401: not logged in, bad credentials, or inactive account. */
public class UnauthorizedException extends ApiException {

    public UnauthorizedException(String message) {
        super(HttpStatus.UNAUTHORIZED, message);
    }

    public UnauthorizedException(String message, List<String> details) {
        super(HttpStatus.UNAUTHORIZED, message, details);
    }
}

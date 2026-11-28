package com.ejudiciary.common.exception;

import java.util.List;

import org.springframework.http.HttpStatus;

/** 403: wrong role, or the case is not in the caller's scope (section 6). */
public class ForbiddenException extends ApiException {

    public ForbiddenException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }

    public ForbiddenException(String message, List<String> details) {
        super(HttpStatus.FORBIDDEN, message, details);
    }
}

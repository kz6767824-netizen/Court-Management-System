package com.ejudiciary.common.exception;

import java.util.List;

import org.springframework.http.HttpStatus;

/** 404: the requested record does not exist. */
public class NotFoundException extends ApiException {

    public NotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }

    public NotFoundException(String message, List<String> details) {
        super(HttpStatus.NOT_FOUND, message, details);
    }
}

package com.ejudiciary.common.exception;

import java.util.List;

import org.springframework.http.HttpStatus;

/** 422: well-formed request that breaks a validation rule (missing party, bad date, unknown role...). */
public class InvalidRequestException extends ApiException {

    public InvalidRequestException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, message);
    }

    public InvalidRequestException(String message, List<String> details) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, message, details);
    }
}

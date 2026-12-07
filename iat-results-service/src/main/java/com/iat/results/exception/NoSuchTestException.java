package com.iat.results.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class NoSuchTestException extends RuntimeException {
    public NoSuchTestException(String message) {
        super(message);
    }
}

package com.careeros.careeros_backend.service;

import org.springframework.http.HttpStatus;

public class JSearchException extends RuntimeException {
    private final HttpStatus status;

    public JSearchException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() { return status; }
}

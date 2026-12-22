package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.service.JSearchException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class JSearchErrorHandler {
    @ExceptionHandler(JSearchException.class)
    public ResponseEntity<Map<String, Object>> handle(JSearchException ex) {
        return ResponseEntity.status(ex.getStatus())
            .body(Map.of("success", false, "message", ex.getMessage()));
    }
}

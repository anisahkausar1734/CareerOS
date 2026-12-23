package com.careeros.careeros_backend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {

    private boolean success;

    private String message;

    private String email;

    private String fullName;
    private String role;
    private Boolean emailVerified;
    private Boolean localTestAccess;
    private Boolean mailValidation;
}
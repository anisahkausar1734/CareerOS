package com.careeros.careeros_backend.security;

import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

/** The authenticated account—not a browser-provided email—is the owner. */
public final class AccountAccess {
    private AccountAccess() {}
    public static String normalize(String email) { return email == null ? "" : email.trim().toLowerCase(Locale.ROOT); }
    public static String currentEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName()))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in first");
        return normalize(auth.getName());
    }
    public static String requireEmail(String email) {
        String principal = currentEmail();
        if (!principal.equals(normalize(email)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account access denied");
        return principal;
    }
    public static String ownOrReject(String email) {
        return email == null || email.isBlank() ? currentEmail() : requireEmail(email);
    }
    public static void requireOwnedRecord(String owner) {
        if (owner == null || !currentEmail().equals(normalize(owner)))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Record not found");
    }
}

package com.careeros.careeros_backend.security;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AuthSessionAgeTest {
    @Test void absoluteExpiryIsIndependentOfIdleActivity(){
        long now=1_800_000_000_000L,limit=AuthSessionGuard.MAX_AUTH_AGE_MILLIS;
        assertTrue(AuthSessionGuard.validIssuedAt(now,now));
        assertTrue(AuthSessionGuard.validIssuedAt(now-limit+1,now));
        assertFalse(AuthSessionGuard.validIssuedAt(now-limit,now));
        assertFalse(AuthSessionGuard.validIssuedAt(now-limit-1,now));
        assertFalse(AuthSessionGuard.validIssuedAt(now+1,now));
        assertFalse(AuthSessionGuard.validIssuedAt(null,now));
        assertFalse(AuthSessionGuard.validIssuedAt("1800000000000",now));
        assertFalse(AuthSessionGuard.validIssuedAt(Long.MIN_VALUE,now));
    }
}

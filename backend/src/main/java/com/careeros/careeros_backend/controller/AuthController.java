package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.dto.*;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.security.AttemptLimiter;
import com.careeros.careeros_backend.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final AttemptLimiter limiter;
    private final SecurityContextRepository contextRepository;
    private final CsrfTokenRepository csrfRepository;
    @GetMapping("/test") public String test() { return authService.testConnection(); }
    @GetMapping("/csrf") public ResponseEntity<Map<String,String>> csrf(CsrfToken csrf) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("token", csrf.getToken(), "headerName", csrf.getHeaderName()));
    }
    @PostMapping("/signup") public ResponseEntity<AuthResponse> signup(@RequestBody SignupRequest request, HttpServletRequest servlet) {
        limiter.check(request.getEmail(), servlet.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(authService.signup(request));
    }
    @PostMapping("/login") public ResponseEntity<AuthResponse> login(@RequestBody LoginRequest request, HttpServletRequest servlet, HttpServletResponse response) {
        limiter.check(request.getEmail(), servlet.getRemoteAddr());
        AuthResponse account = authService.login(request);
        HttpSession existing = servlet.getSession(false);
        if (existing != null) existing.invalidate(); // session fixation protection and old CSRF invalidation
        servlet.getSession(true);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(account.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_STUDENT"))));
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, servlet, response);
        csrfRepository.saveToken(null, servlet, response);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(account);
    }
    @GetMapping("/me") public ResponseEntity<AuthResponse> me() { return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(authService.me(AccountAccess.currentEmail())); }
}

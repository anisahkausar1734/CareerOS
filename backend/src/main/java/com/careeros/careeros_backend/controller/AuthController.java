package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.dto.*;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.security.AttemptLimiter;
import com.careeros.careeros_backend.security.AuthSessionGuard;
import com.careeros.careeros_backend.service.AccountActionsService;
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
    private final AccountActionsService actions;
    private final AttemptLimiter limiter;
    private final SecurityContextRepository contextRepository;
    private final CsrfTokenRepository csrfRepository;
    @GetMapping("/test") public String test() { return authService.testConnection(); }
    @GetMapping("/csrf") public ResponseEntity<Map<String,String>> csrf(CsrfToken csrf) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("token", csrf.getToken(), "headerName", csrf.getHeaderName()));
    }
    @PostMapping("/signup") public ResponseEntity<AuthResponse> signup(@RequestBody SignupRequest request, HttpServletRequest servlet) {
        limiter.check(request.getEmail(), servlet.getRemoteAddr());
        limiter.emailAction("verify",request.getEmail(),servlet.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(authService.signup(request));
    }
    @PostMapping("/login") public ResponseEntity<AuthResponse> login(@RequestBody LoginRequest request, HttpServletRequest servlet, HttpServletResponse response) {
        limiter.check(request.getEmail(), servlet.getRemoteAddr());
        AuthService.LoginResult login=authService.login(request);AuthResponse account=login.response();
        HttpSession existing = servlet.getSession(false);
        if (existing != null) existing.invalidate(); // session fixation protection and old CSRF invalidation
        servlet.getSession(true).setAttribute(AuthSessionGuard.VERSION_ATTRIBUTE,login.authVersion());
        servlet.getSession().setAttribute(AuthSessionGuard.INCARNATION_ATTRIBUTE,login.userId());
        servlet.getSession().setAttribute(AuthSessionGuard.ISSUED_AT_ATTRIBUTE,System.currentTimeMillis());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(account.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_STUDENT"))));
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, servlet, response);
        csrfRepository.saveToken(null, servlet, response);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(account);
    }
    @GetMapping("/me") public ResponseEntity<AuthResponse> me() { return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(authService.me(AccountAccess.currentEmail())); }
    public record EmailRequest(String email){}
    public record VerificationRequest(String token,String newPassword,String fullName,Boolean adult,String privacyVersion){@Override public String toString(){return "VerificationRequest[redacted]";}}
    public record CodeRequest(String token,String newPassword){@Override public String toString(){return "CodeRequest[redacted]";}}
    public record ChangeRequest(String currentPassword,String newPassword){@Override public String toString(){return "ChangeRequest[redacted]";}}
    private static ResponseEntity<Map<String,String>> generic(String message){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("message",message));}
    private static final String MAIL_MESSAGE="If an eligible account exists and delivery is configured, a code can be sent.";
    @PostMapping("/verification/request") public ResponseEntity<Map<String,String>> requestVerification(@RequestBody EmailRequest request,HttpServletRequest servlet){
        limiter.emailAction("verify",request.email(),servlet.getRemoteAddr());actions.requestVerification(request.email());return generic(MAIL_MESSAGE);
    }
    @PostMapping("/verification/confirm") public ResponseEntity<Map<String,String>> confirmVerification(@RequestBody VerificationRequest request,HttpServletRequest servlet){
        limiter.tokenAction("verify",servlet.getRemoteAddr());actions.verify(request.token(),request.newPassword(),request.fullName(),request.adult(),request.privacyVersion());invalidate(servlet);return generic("Email verified. Sign in with the password you chose.");
    }
    @PostMapping("/password/reset/request") public ResponseEntity<Map<String,String>> requestReset(@RequestBody EmailRequest request,HttpServletRequest servlet){
        limiter.emailAction("reset",request.email(),servlet.getRemoteAddr());actions.requestReset(request.email());return generic(MAIL_MESSAGE);
    }
    @PostMapping("/password/reset/confirm") public ResponseEntity<Map<String,String>> confirmReset(@RequestBody CodeRequest request,HttpServletRequest servlet){
        limiter.tokenAction("reset",servlet.getRemoteAddr());actions.reset(request.token(),request.newPassword());invalidate(servlet);return generic("Password reset. Sign in again.");
    }
    @PostMapping("/password/change") public ResponseEntity<Map<String,String>> changePassword(@RequestBody ChangeRequest request,HttpServletRequest servlet){
        String email=AccountAccess.currentEmail();limiter.passwordChange(email,servlet.getRemoteAddr());actions.change(email,request.currentPassword(),request.newPassword());invalidate(servlet);return generic("Password changed. Sign in again.");
    }
    private static void invalidate(HttpServletRequest servlet){HttpSession session=servlet.getSession(false);if(session!=null)session.invalidate();SecurityContextHolder.clearContext();}
}

package com.careeros.careeros_backend.controller;
import com.careeros.careeros_backend.security.*;
import com.careeros.careeros_backend.service.HostedBetaAccountService;
import jakarta.servlet.http.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController @RequestMapping("/api/beta") @RequiredArgsConstructor
public class HostedBetaController {
    private final HostedBetaAccountService service;
    private final AttemptLimiter limiter;
    @GetMapping("/status") public ResponseEntity<HostedBetaAccountService.Status> status(){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.status());}
    @PostMapping("/signup") public ResponseEntity<Map<String,String>> signup(@RequestBody HostedBetaAccountService.Signup request,HttpServletRequest servlet){
        limiter.check(request.email(),servlet.getRemoteAddr());limiter.emailAction("verify",request.email(),servlet.getRemoteAddr());
        service.signup(request);return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(Map.of("message","If verification delivery is configured, check your inbox or request a new verification code."));
    }
    @PostMapping("/withdraw") public ResponseEntity<Map<String,String>> withdraw(@RequestBody HostedBetaAccountService.Withdrawal request,HttpServletRequest servlet){
        String email=AccountAccess.currentEmail();limiter.privacyErase(email,servlet.getRemoteAddr());service.withdraw(email,request);
        HttpSession session=servlet.getSession(false);if(session!=null)session.invalidate();SecurityContextHolder.clearContext();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("message","Beta access withdrawn. Account disabled; contact the operator for data erasure."));
    }
}

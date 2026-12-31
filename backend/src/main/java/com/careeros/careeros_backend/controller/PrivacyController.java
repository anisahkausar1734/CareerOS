package com.careeros.careeros_backend.controller;

import com.careeros.careeros_backend.security.*;
import com.careeros.careeros_backend.config.HostedBetaPolicy;
import org.springframework.core.env.Environment;
import com.careeros.careeros_backend.service.LocalPrivacyService;
import jakarta.servlet.http.*;
import org.springframework.http.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/privacy")
public class PrivacyController {
    private final LocalPrivacyService privacy;
    private final AttemptLimiter limiter;
    private final Environment env;
    public PrivacyController(LocalPrivacyService privacy,AttemptLimiter limiter,Environment env){this.privacy=privacy;this.limiter=limiter;this.env=env;}
    @GetMapping("/export") public ResponseEntity<Map<String,Object>> exportOwn(){
        var beta=HostedBetaPolicy.from(env);
        boolean full=beta.full();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("Content-Disposition","attachment; filename="+(full?"careeros-full-data.json":beta.enabled()?"careeros-beta-data.json":"careeros-local-data.json")).body(full?privacy.exportFull(AccountAccess.currentEmail()):beta.enabled()?privacy.exportBeta(AccountAccess.currentEmail()):privacy.export(AccountAccess.currentEmail()));
    }
    public record EraseRequest(String currentPassword,String confirmation){@Override public String toString(){return "EraseRequest[redacted]";}}
    @PostMapping("/erase") public ResponseEntity<Map<String,String>> eraseOwn(@RequestBody EraseRequest req,HttpServletRequest request,HttpServletResponse response){
        String email=AccountAccess.currentEmail();limiter.privacyErase(email,request.getRemoteAddr());
        boolean completed=privacy.erase(email,req.currentPassword(),req.confirmation());
        HttpSession session=request.getSession(false);if(session!=null)session.invalidate();
        SecurityContextHolder.clearContext();
        response.addHeader("Set-Cookie","JSESSIONID=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax");
        return ResponseEntity.status(completed?HttpStatus.OK:HttpStatus.ACCEPTED).cacheControl(CacheControl.noStore()).body(Map.of("status",completed?"LOCAL_ERASED":"PENDING_LOCAL_ERASURE"));
    }
}

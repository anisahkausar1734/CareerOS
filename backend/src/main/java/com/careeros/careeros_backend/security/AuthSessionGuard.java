package com.careeros.careeros_backend.security;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.service.AccountCredentialStore;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import jakarta.servlet.http.*;
import java.util.Set;
@Component
public class AuthSessionGuard implements HandlerInterceptor,WebMvcConfigurer {
    public static final String INCARNATION_ATTRIBUTE="careeros.auth.accountId";
    public static final String VERSION_ATTRIBUTE="careeros.auth.version";
    public static final String ISSUED_AT_ATTRIBUTE="careeros.auth.issuedAtMillis";
    public static final long MAX_AUTH_AGE_MILLIS=java.time.Duration.ofHours(8).toMillis();
    private final UserRepository users;private final LocalAccountPolicy policy;
    private static final Set<String> PUBLIC=Set.of("/api/beta/status","/api/beta/signup","/api/hosted-validation/capabilities","/api/auth/test","/api/auth/csrf","/api/auth/login","/api/auth/signup","/api/auth/verification/request","/api/auth/verification/confirm","/api/auth/password/reset/request","/api/auth/password/reset/confirm");
    public AuthSessionGuard(UserRepository users,LocalAccountPolicy policy){this.users=users;this.policy=policy;}
    @Override public boolean preHandle(HttpServletRequest req,HttpServletResponse res,Object handler){
        if(PUBLIC.contains(req.getServletPath())||PUBLIC.contains(req.getRequestURI())||"OPTIONS".equals(req.getMethod()))return true;
        var session=req.getSession(false);var user=users.findByEmail(AccountAccess.currentEmail()).orElse(null);
        Object version=session==null?null:session.getAttribute(VERSION_ATTRIBUTE);
        Object accountId=session==null?null:session.getAttribute(INCARNATION_ATTRIBUTE);
        Object issuedAt=session==null?null:session.getAttribute(ISSUED_AT_ATTRIBUTE);
        if(!validIssuedAt(issuedAt,System.currentTimeMillis())||!OwnerScope.supported(user)||user.getId()==null||!user.getId().equals(accountId)||!Boolean.TRUE.equals(user.getIsActive())||!Boolean.TRUE.equals(user.getIsEmailVerified())||user.getPassword()==null||user.getPassword().isBlank()||!policy.permits(user)||!(version instanceof Long v)||v.longValue()!=AccountCredentialStore.version(user)){
            if(session!=null)session.invalidate();SecurityContextHolder.clearContext();
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Session expired. Sign in again.");
        }
        OwnerScope.bind(req,user);
        return true;
    }
    static boolean validIssuedAt(Object value,long now){
        return value instanceof Long issued&&issued>=0&&issued<=now&&now-issued<MAX_AUTH_AGE_MILLIS;
    }
    @Override public void addInterceptors(InterceptorRegistry registry){registry.addInterceptor(this).addPathPatterns("/api/**").order(-10);}
}

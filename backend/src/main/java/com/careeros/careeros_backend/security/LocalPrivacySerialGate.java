package com.careeros.careeros_backend.security;

import jakarta.servlet.http.*;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.*;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Reviewed local, synchronous, single-process API: serialize requests (including
 * public signup/reset/verification) before the account guard. No multi-instance guarantee.
 * Erasure retry uses the same mutex. Never enable erasure with other database writers.
 */
@Configuration
@ConditionalOnProperty(name="careeros.privacy.single-instance-erase",havingValue="true")
public class LocalPrivacySerialGate implements WebMvcConfigurer {
    public static final ReentrantLock LOCK = new ReentrantLock(true);
    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor(){
            @Override public boolean preHandle(HttpServletRequest req,HttpServletResponse res,Object h){LOCK.lock();return true;}
            @Override public void afterCompletion(HttpServletRequest req,HttpServletResponse res,Object h,Exception ex){LOCK.unlock();}
        }).addPathPatterns("/api/**").order(-100);
    }
}

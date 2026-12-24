package com.careeros.careeros_backend.config;

import jakarta.servlet.http.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.*;
import java.util.Map;
import java.util.Set;

/** Isolated synthetic-only account and private-record lifecycle; no provider call or external email. */
@Configuration(proxyBeanMethods=false)
@ConditionalOnProperty(name="careeros.privacy.single-instance-erase",havingValue="true")
public class PrivacyValidationMethodGate implements WebMvcConfigurer,HandlerInterceptor {
    private static final Map<String,Set<String>> METHODS=Map.of(
        "AuthController",Set.of("test","csrf","signup","login","me","changePassword"),
        "StudentProfileController",Set.of("saveProfile","getProfile","updateProfile"),
        "ResumeController",Set.of("uploadResume","getResume","downloadOwnResume","deleteResume"),
        "LocalResumeReviewController",Set.of("getOwnReview","reanalyzeOwnReview"),
        "PrivacyController",Set.of("exportOwn","eraseOwn"));
    @Override public boolean preHandle(HttpServletRequest req,HttpServletResponse res,Object handler){
        if(handler instanceof HandlerMethod method&&METHODS.getOrDefault(method.getBeanType().getSimpleName(),Set.of()).contains(method.getMethod().getName()))return true;
        throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Closed synthetic privacy validation");
    }
    @Override public void addInterceptors(InterceptorRegistry registry){registry.addInterceptor(this).addPathPatterns("/api/**").order(-90);}
}

package com.careeros.careeros_backend.config;

import com.careeros.careeros_backend.controller.AuthController;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Local controlled-inbox validation is auth-only, not a student-data sandbox. */
@Configuration(proxyBeanMethods=false)
@ConditionalOnProperty(name="careeros.mail-validation.enabled",havingValue="true")
public class MailValidationMethodGate implements WebMvcConfigurer,HandlerInterceptor {
    @org.springframework.beans.factory.annotation.Autowired private org.springframework.core.env.Environment environment;
    @Override public boolean preHandle(HttpServletRequest req,HttpServletResponse res,Object handler){
        if(!(handler instanceof HandlerMethod method)||(!AuthController.class.isAssignableFrom(method.getBeanType())&&!(environment!=null&&HostedValidationPolicy.from(environment).mail()&&"HostedValidationController".equals(method.getBeanType().getSimpleName())&&"capabilities".equals(method.getMethod().getName()))))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Closed mail validation: only account verification and recovery are available");
        return true;
    }
    @Override public void addInterceptors(InterceptorRegistry registry){registry.addInterceptor(this).addPathPatterns("/api/**").order(-100);}
}

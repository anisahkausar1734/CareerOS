package com.careeros.careeros_backend.config;

import com.careeros.careeros_backend.controller.AuthController;
import com.careeros.careeros_backend.controller.StudentProfileController;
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
import java.util.Set;

/** Validation-only: exercise authentication and read-only fixture ownership; never collect students or call providers. */
@Configuration(proxyBeanMethods=false)
@ConditionalOnProperty(name="careeros.session-validation.enabled",havingValue="true")
public class SessionValidationMethodGate implements WebMvcConfigurer,HandlerInterceptor {
    private static final Set<String> AUTH=Set.of("test","csrf","login","me","changePassword");
    @Override public boolean preHandle(HttpServletRequest req,HttpServletResponse res,Object handler){
        if(handler instanceof HandlerMethod m){
            Class<?> type=m.getBeanType();String name=m.getMethod().getName();
            if(AuthController.class.isAssignableFrom(type)&&AUTH.contains(name))return true;
            if(StudentProfileController.class.isAssignableFrom(type)&&"getProfile".equals(name)&&"GET".equals(req.getMethod()))return true;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Closed session validation: only synthetic authentication and read-only fixture records are available");
    }
    @Override public void addInterceptors(InterceptorRegistry registry){registry.addInterceptor(this).addPathPatterns("/api/**").order(-100);}
}

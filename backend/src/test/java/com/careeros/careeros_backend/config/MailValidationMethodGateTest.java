package com.careeros.careeros_backend.config;

import com.careeros.careeros_backend.controller.AuthController;
import com.careeros.careeros_backend.controller.StudentProfileController;
import com.careeros.careeros_backend.controller.ResumeController;
import com.careeros.careeros_backend.controller.PrivacyController;
import com.careeros.careeros_backend.controller.LocalPortfolioController;
import com.careeros.careeros_backend.controller.JobRecommendationController;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;
import java.lang.reflect.Method;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class MailValidationMethodGateTest {
    @Test void actualAuthMethodAllowedButEveryStudentDataHandlerDenied() throws Exception{
        var gate=new MailValidationMethodGate();
        var req=new MockHttpServletRequest("GET","/api/auth/csrf");var res=new MockHttpServletResponse();
        assertTrue(gate.preHandle(req,res,new HandlerMethod(mock(AuthController.class),AuthController.class.getMethod("csrf",CsrfToken.class))));
        for(Class<?> type:new Class<?>[]{ StudentProfileController.class,ResumeController.class,PrivacyController.class,LocalPortfolioController.class,JobRecommendationController.class }){
            Method method=type.getDeclaredMethods()[0];
            var denied=assertThrows(ResponseStatusException.class,()->gate.preHandle(req,res,new HandlerMethod(mock(type),method)));
            assertEquals(403,denied.getStatusCode().value());
        }
        assertThrows(ResponseStatusException.class,()->gate.preHandle(req,res,new Object()));
    }
}

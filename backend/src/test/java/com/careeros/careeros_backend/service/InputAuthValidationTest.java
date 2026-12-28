package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.config.StrictRequestJsonAdvice;
import com.careeros.careeros_backend.controller.*;
import com.careeros.careeros_backend.security.AccountAccess;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class InputAuthValidationTest {
    @Test void practicalAccountEmailRejectsMalformedLabelsDotsAndLength(){
        for(String email:new String[]{"an.isah+tag@example.test","a_b@sub.example.test","a%b@example.test","a-b@x.example.org"})
            assertTrue(AuthService.validEmail(email),email);
        assertTrue(AuthService.validEmail(AccountAccess.normalize(" A.B+tag@EXAMPLE.TEST ")));
        assertTrue(AuthService.validEmail("a".repeat(64)+"@"+"b".repeat(63)+".test"));
        for(String email:new String[]{"","abc","a@@example.test",".a@example.test","a.@example.test","a..b@example.test",
                "a@-bad.test","a@bad-.test","a@bad..test","a@bad.test.","a@bad","a@bad.t","a @bad.test",
                "a".repeat(65)+"@example.test","a@"+"b".repeat(64)+".test","a@"+"b".repeat(63)+"."+"c".repeat(63)+"."+"d".repeat(63)+"."+"e".repeat(63)+".test",
                "अ@example.test","a@例.example"})
            assertFalse(AuthService.validEmail(email),email);
    }
    @Test void optionalSignupNameAndPasswordPoliciesDoNotBreakLegacyLogin(){
        assertEquals("Student",AuthInputPolicy.signupName(null));assertEquals("Student",AuthInputPolicy.signupName("   "));
        assertEquals("अनिशा",AuthInputPolicy.signupName("  अनिशा  "));
        assertEquals("O'Connor",AuthInputPolicy.signupName("O'Connor"));
        assertThrows(ResponseStatusException.class,()->AuthInputPolicy.signupName("12345"));
        assertThrows(ResponseStatusException.class,()->AuthInputPolicy.signupName("\n"));
        assertThrows(ResponseStatusException.class,()->AuthInputPolicy.signupName("a".repeat(101)));
        assertTrue(AuthInputPolicy.validExistingPassword("legacy"));
        assertFalse(AuthInputPolicy.validNewPassword("legacy"));
        assertTrue(AuthInputPolicy.validNewPassword("safe fiction-pass"));
        assertTrue(AuthInputPolicy.validNewPassword("é".repeat(36)));
        assertTrue(AuthInputPolicy.validNewPassword("😀".repeat(12)));
        assertFalse(AuthInputPolicy.validNewPassword("😀".repeat(6)));
        assertFalse(AuthInputPolicy.validNewPassword("é".repeat(37)));
        assertFalse(AuthInputPolicy.validNewPassword(" ".repeat(12)));
        assertFalse(AuthInputPolicy.validNewPassword("fictional-pass"+(char)0));
        assertFalse(AuthInputPolicy.validExistingPassword("x"+(char)0xD800));
        assertThrows(ResponseStatusException.class,()->AccountActionsService.validatePassword("short"));
    }

    private static MethodParameter body(Class<?> controller,String methodName){
        for(Method method:controller.getDeclaredMethods())if(method.getName().equals(methodName))
            for(int i=0;i<method.getParameterCount();i++)
                if(method.getParameters()[i].isAnnotationPresent(RequestBody.class))return new MethodParameter(method,i);
        throw new AssertionError("Expected actual request-body method: "+controller.getName()+"."+methodName);
    }
    private static void validate(MethodParameter parameter,String json)throws Exception{
        var advice=new StrictRequestJsonAdvice();
        assertTrue(advice.supports(parameter,parameter.getGenericParameterType(),null));
        var input=new MockHttpInputMessage(json.getBytes(StandardCharsets.UTF_8));
        input.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        var checked=advice.beforeBodyRead(input,parameter,parameter.getGenericParameterType(),null);
        assertArrayEquals(json.getBytes(StandardCharsets.UTF_8),checked.getBody().readAllBytes());
    }
    private static void reject(MethodParameter parameter,String json,HttpStatus status){
        assertEquals(status,assertThrows(ResponseStatusException.class,()->validate(parameter,json)).getStatusCode());
    }

    @Test void actualControllerParametersRejectWrongJsonTypesAndKeepLegacyUnknowns()throws Exception{
        var signup=body(AuthController.class,"signup");
        validate(signup,"{\"email\":\"fiction@example.test\",\"password\":\"synthetic-password\",\"role\":\"ADMIN\"}");
        reject(signup,"{\"email\":\"fiction@example.test\",\"password\":123456789012}",HttpStatus.BAD_REQUEST);
        reject(signup,"{\"email\":\"a@example.test\",\"email\":\"b@example.test\"}",HttpStatus.BAD_REQUEST);
        reject(signup,"{}{}",HttpStatus.BAD_REQUEST);
        reject(signup,"[]",HttpStatus.BAD_REQUEST);
        var verify=body(AuthController.class,"confirmVerification");
        reject(verify,"{\"token\":123,\"newPassword\":\"synthetic-password\"}",HttpStatus.BAD_REQUEST);
        var profile=body(StudentProfileController.class,"saveProfile");
        validate(profile,"{\"fullName\":\"Fictional\",\"skills\":[\"Java\",\"C++\"],\"weeklyHours\":2,\"exploring\":false,\"graduationYear\":null}");
        reject(profile,"{\"weeklyHours\":2.7}",HttpStatus.BAD_REQUEST);
        reject(profile,"{\"weeklyHours\":\"2\"}",HttpStatus.BAD_REQUEST);
        reject(profile,"{\"skills\":[123]}",HttpStatus.BAD_REQUEST);
        reject(profile,"{\"skills\":\"Java\"}",HttpStatus.BAD_REQUEST);
        reject(profile,"{\"exploring\":\"true\"}",HttpStatus.BAD_REQUEST);
        reject(profile,"{\"graduationYear\":999999999999999999999}",HttpStatus.BAD_REQUEST);
        var milestone=body(LocalRoadmapController.class,"updateOwnProgress");
        validate(milestone,"{\"completed\":true}");
        reject(milestone,"{\"completed\":\"true\"}",HttpStatus.BAD_REQUEST);
        var repository=body(PublicRepositoryEvidenceController.class,"analyzePublic");
        reject(repository,"{\"inspectArchive\":\"true\"}",HttpStatus.BAD_REQUEST);
        var application=body(ApplicationController.class,"addApplication");
        reject(application,"{\"applicationDate\":20260101}",HttpStatus.BAD_REQUEST);
        validate(application,"{\"applicationDate\":\"2026-12-22\"}");
        // No Content-Length supplied; the byte read must independently enforce the limit.
        reject(signup,"{\"password\":\""+ "x".repeat(128*1024)+"\"}",HttpStatus.PAYLOAD_TOO_LARGE);
    }
}

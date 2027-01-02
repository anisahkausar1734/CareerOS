package com.careeros.careeros_backend.config;

import com.careeros.careeros_backend.controller.AuthController;
import com.careeros.careeros_backend.dto.*;
import com.careeros.careeros_backend.service.AiCopilotProtocol;
import com.careeros.careeros_backend.service.PublicRepositoryEvidenceService;
import org.springframework.core.MethodParameter;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;
import java.lang.reflect.Type;
import java.io.*;
import java.util.Arrays;
import java.util.Objects;

/** Restrict actual deserialized input, not merely a frontend field or route.
 * No user-provided profile, third-party prompt, raw record or arbitrary repository
 * can enter the temporary integration smoke path. */
@ControllerAdvice
@org.springframework.core.annotation.Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE)
public class HostedValidationBodyGate extends RequestBodyAdviceAdapter {
    private final HostedValidationPolicy validation;
    public HostedValidationBodyGate(Environment env){validation=HostedValidationPolicy.from(env);}
    @Override public boolean supports(MethodParameter parameter,Type targetType,Class<? extends HttpMessageConverter<?>> converterType){return validation.enabled();}
    @Override public HttpInputMessage beforeBodyRead(HttpInputMessage message,MethodParameter parameter,Type type,Class<? extends HttpMessageConverter<?>> converterType)throws IOException{
        if(!validation.active())throw denied();
        byte[] bytes=message.getBody().readNBytes(8193);
        if(bytes.length<1||bytes.length>8192)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Validation input exceeds the fixed JSON limit");
        return new HttpInputMessage(){
            public HttpHeaders getHeaders(){return message.getHeaders();}
            public InputStream getBody(){return new ByteArrayInputStream(bytes);}
        };
    }
    @Override public Object afterBodyRead(Object body,HttpInputMessage message,MethodParameter parameter,Type targetType,Class<? extends HttpMessageConverter<?>> converterType){
        validate(validation,body);return body;
    }
    private static boolean blank(String s){return s==null||s.isEmpty();}
    private static boolean allNull(Object...values){return Arrays.stream(values).allMatch(Objects::isNull);}
    static void validate(HostedValidationPolicy v,Object body){
        if(!v.enabled())return;
        if(!v.active())throw denied();
        boolean valid=false;
        if(body instanceof LoginRequest r)valid=v.account().equals(r.getEmail());
        else if(body instanceof SignupRequest r)valid=v.mail()&&v.account().equals(r.getEmail())&&
            allNull(r.getCollege(),r.getBranch(),r.getGraduationYear(),r.getTargetRole());
        else if(body instanceof AuthController.EmailRequest r)valid=v.mail()&&v.account().equals(r.email());
        else if(body instanceof AuthController.VerificationRequest r)valid=v.mail()&&allNull(r.fullName(),r.adult(),r.privacyVersion());
        else if(body instanceof AuthController.CodeRequest||body instanceof AuthController.ChangeRequest)valid=v.mail();
        else if(v.integration()&&"jsearch".equals(v.provider())&&body instanceof JobSearchRequest r)
            valid="Software Engineer".equals(r.getRole())&&"India".equals(r.getCity())&&blank(r.getWorkMode())&&blank(r.getEmploymentType())&&blank(r.getExperience())&&blank(r.getDreamCompany());
        else if(v.integration()&&"github".equals(v.provider())&&body instanceof PublicRepositoryEvidenceService.Request r)
            valid=HostedValidationPolicy.REPOSITORY.equals(r.repositoryUrl())&&!Boolean.TRUE.equals(r.refresh())&&r.projectId()==null&&Boolean.TRUE.equals(r.inspectSource())&&Boolean.TRUE.equals(r.inspectArchive());
        else if(v.integration()&&"groq".equals(v.provider())&&body instanceof AiCopilotProtocol.PreviewRequest r)
            valid=HostedValidationPolicy.QUESTION.equals(r.question())&&"ENGLISH".equals(r.language())&&Boolean.FALSE.equals(r.includeProfile())&&Boolean.FALSE.equals(r.regenerate())&&
                allNull(r.feature(),r.includeFeatureContext(),r.referenceId(),r.referenceRevision(),r.referenceVersion(),r.priorResultId(),r.priorRevision(),r.priorSummary(),r.threadId(),r.threadRevision(),r.threadSummary());
        else if(v.integration()&&"groq".equals(v.provider())&&body instanceof AiCopilotProtocol.GenerateRequest r)
            valid=HostedValidationPolicy.QUESTION.equals(r.question())&&"ENGLISH".equals(r.language())&&Boolean.FALSE.equals(r.includeProfile())&&Boolean.FALSE.equals(r.regenerate())&&Boolean.TRUE.equals(r.adultConfirmed())&&Boolean.TRUE.equals(r.consent())&&
                allNull(r.feature(),r.includeFeatureContext(),r.referenceId(),r.referenceRevision(),r.referenceVersion(),r.priorResultId(),r.priorRevision(),r.priorSummary(),r.threadId(),r.threadRevision(),r.threadSummary());
        if(!valid)throw denied();
    }
    private static ResponseStatusException denied(){return new ResponseStatusException(HttpStatus.FORBIDDEN,"Only the controlled validation fixture is allowed");}
}

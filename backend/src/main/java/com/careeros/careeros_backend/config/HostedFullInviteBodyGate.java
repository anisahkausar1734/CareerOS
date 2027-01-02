package com.careeros.careeros_backend.config;

import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import org.springframework.core.MethodParameter;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;
import tools.jackson.databind.*;
import tools.jackson.databind.json.JsonMapper;

/** Per-handler bounded JSON before deserialization; strict top-level fields
 * plus existing StrictRequestJsonAdvice canonical nested/type validation. */
@ControllerAdvice
@org.springframework.core.annotation.Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE)
public class HostedFullInviteBodyGate extends RequestBodyAdviceAdapter {
    private static final JsonMapper JSON=JsonMapper.builder().enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    private final HostedBetaPolicy beta;
    public HostedFullInviteBodyGate(Environment env){beta=HostedBetaPolicy.from(env);}
    @Override public boolean supports(MethodParameter parameter,Type type,Class<? extends HttpMessageConverter<?>> converter){return beta.full();}
    @Override public HttpInputMessage beforeBodyRead(HttpInputMessage message,MethodParameter parameter,Type type,Class<? extends HttpMessageConverter<?>> converter)throws IOException{
        String controller=parameter.getContainingClass().getSimpleName(),method=parameter.getMethod().getName();
        int cap=HostedFullInviteGate.jsonCap(controller,method);
        if(!beta.active()||cap<=0)throw denied();
        byte[] bytes=message.getBody().readNBytes(cap+1);
        if(bytes.length==0||bytes.length>cap)throw denied();
        try{validate(controller,method,parameter.getParameterType(),JSON.readTree(bytes),beta.emailAllowlistedSignup());}
        catch(ResponseStatusException e){throw e;}catch(RuntimeException malformed){throw denied();}
        return new HttpInputMessage(){public HttpHeaders getHeaders(){return message.getHeaders();}public InputStream getBody(){return new ByteArrayInputStream(bytes);}};
    }
    static void validate(String controller,String method,Class<?> type,JsonNode node){validate(controller,method,type,node,false);}
    static void validate(String controller,String method,Class<?> type,JsonNode node,boolean emailOnly){
        if(HostedFullInviteGate.jsonCap(controller,method)<=0||node==null||!node.isObject())throw denied();
        if(Set.of("AuthController","HostedBetaController","HostedBetaProfileController").contains(controller)){
            HostedBetaBodyGate.validate(controller,method,node,emailOnly);return;
        }
        Set<String> fields=new HashSet<>();
        if(type.isRecord())for(var component:type.getRecordComponents())fields.add(component.getName());
        else if(type==com.careeros.careeros_backend.dto.StudentProfileRequest.class||type==com.careeros.careeros_backend.dto.ApplicationRequest.class||type==com.careeros.careeros_backend.dto.JobSearchRequest.class){
            for(Field field:type.getDeclaredFields())if(!Modifier.isStatic(field.getModifiers())&&!field.isSynthetic()&&!field.isAnnotationPresent(com.fasterxml.jackson.annotation.JsonIgnore.class))fields.add(field.getName());
        }else throw denied();
        if(!fields.containsAll(node.propertyNames()))throw denied();
        if(type==com.careeros.careeros_backend.dto.ApplicationRequest.class)com.careeros.careeros_backend.dto.ApplicationRequest.validateJsonShape(node);
        // Generic field shape and specialized deep schemas are enforced by StrictRequestJsonAdvice.
    }
    private static ResponseStatusException denied(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Only the reviewed full invite request fields are accepted");}
}

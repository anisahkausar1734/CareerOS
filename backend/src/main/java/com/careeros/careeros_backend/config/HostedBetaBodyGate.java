package com.careeros.careeros_backend.config;

import org.springframework.core.MethodParameter;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;
import tools.jackson.databind.*;
import tools.jackson.databind.json.JsonMapper;
import java.io.*;
import java.lang.reflect.Type;
import java.util.*;

/** Limit actual body bytes and keys before binding, including chunked transport.
 * Never silently accept hidden fields/unknown records from ordinary student UI. */
@ControllerAdvice
@org.springframework.core.annotation.Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE)
public class HostedBetaBodyGate extends RequestBodyAdviceAdapter {
    private static final JsonMapper JSON=JsonMapper.builder().enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY).enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    private final HostedBetaPolicy beta;
    static final Set<String> PROFILE=Set.of("fullName","degree","branch","currentYear","graduationYear","dreamRole","exploring","nextGoal","nextGoals","weeklyHours","skills");
    static final Set<String> QUESTIONS=Set.of("Which skills should I learn next?","What should I do next in my roadmap?");
    public HostedBetaBodyGate(Environment env){beta=HostedBetaPolicy.from(env);}
    @Override public boolean supports(MethodParameter parameter,Type targetType,Class<? extends HttpMessageConverter<?>> converter){return beta.enabled()&&!beta.full();}
    @Override public HttpInputMessage beforeBodyRead(HttpInputMessage message,MethodParameter parameter,Type type,Class<? extends HttpMessageConverter<?>> converter)throws IOException{
        if(!beta.active())throw denied();
        byte[] bytes=message.getBody().readNBytes(8193);
        if(bytes.length==0||bytes.length>8192)throw denied();
        try{validate(parameter.getContainingClass().getSimpleName(),parameter.getMethod().getName(),JSON.readTree(bytes));}
        catch(ResponseStatusException e){throw e;}catch(RuntimeException malformed){throw denied();}
        return new HttpInputMessage(){public HttpHeaders getHeaders(){return message.getHeaders();}public InputStream getBody(){return new ByteArrayInputStream(bytes);}};
    }
    static void validate(String controller,String method,JsonNode node){validate(controller,method,node,false);}
    static void validate(String controller,String method,JsonNode node,boolean emailOnly){
        String key=controller+"."+method;
        if(node==null||!node.isObject())throw denied();
        Set<String> fields=switch(key){
            case "HostedBetaController.signup" -> emailOnly?Set.of("email","fullName","adult","privacyVersion"):Set.of("email","fullName","password","inviteToken","adult","privacyVersion");
            case "HostedBetaController.withdraw" -> Set.of("currentPassword","confirmation");
            case "HostedBetaProfileController.saveOwn","HostedBetaProfileController.editOwn" -> PROFILE;
            case "AuthController.login" -> Set.of("email","password");
            case "AuthController.requestVerification","AuthController.requestReset" -> Set.of("email");
            case "AuthController.confirmVerification" -> emailOnly?Set.of("token","newPassword","fullName","adult","privacyVersion"):Set.of("token","newPassword");
            case "AuthController.confirmReset" -> Set.of("token","newPassword");
            case "AuthController.changePassword" -> Set.of("currentPassword","newPassword");
            case "LocalRoadmapController.updateOwnProgress" -> Set.of("planToken","milestoneId","completed");
            case "LocalCareerCopilotController.askOwn" -> Set.of("question");
            default -> throw denied();
        };
        if(!fields.containsAll(node.propertyNames()))throw denied();
        if(key.equals("HostedBetaController.signup")){
            Set<String> required=new HashSet<>(fields);if(!emailOnly)required.remove("password");
            if(!node.propertyNames().containsAll(required))throw denied();
            // Old clients may still send a password. Never require or use it.
            if(node.has("password")&&!node.path("password").isTextual())throw denied();
        }else if(!key.startsWith("HostedBetaProfileController.")&&!new HashSet<>(node.propertyNames()).equals(fields))throw denied();
        if(key.equals("LocalCareerCopilotController.askOwn")&&(!node.path("question").isTextual()||!QUESTIONS.contains(node.path("question").asText())))throw denied();
        if(key.startsWith("HostedBetaProfileController.")){
            if(!node.path("fullName").isTextual())throw denied();
            for(String field:List.of("fullName","degree","branch","currentYear","dreamRole","nextGoal")){
                var value=node.get(field);if(value!=null&&!value.isNull()&&(!value.isTextual()||!minimalText(value.asText(),field.equals("fullName")?60:100)))throw denied();
            }
            for(String field:List.of("graduationYear","weeklyHours")){var n=node.get(field);if(n!=null&&!n.isNull()&&(!n.isIntegralNumber()||!n.canConvertToInt()))throw denied();}
            var exploring=node.get("exploring");if(exploring!=null&&!exploring.isNull()&&!exploring.isBoolean())throw denied();
            var goals=node.get("nextGoals");
            if(goals!=null&&!goals.isNull()){
                if(!goals.isArray()||goals.size()>6)throw denied();
                for(var goal:goals)if(!goal.isTextual()||!minimalText(goal.asText(),30))throw denied();
            }
            var skills=node.get("skills");
            if(skills!=null&&!skills.isNull()){
                if(!skills.isArray()||skills.size()>40)throw denied();
                for(var skill:skills)if(!skill.isTextual()||!minimalText(skill.asText(),60))throw denied();
            }
        }
    }
    private static boolean minimalText(String s,int max){return s.length()<=max&&!s.matches("(?is).*(?:@|https?://|www\\.|\\b\\d{7,}\\b).*")&&!s.codePoints().anyMatch(Character::isISOControl);}
    private static ResponseStatusException denied(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Only the limited beta fields are accepted");}
}

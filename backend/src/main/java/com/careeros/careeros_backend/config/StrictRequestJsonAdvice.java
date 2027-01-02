package com.careeros.careeros_backend.config;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.time.LocalDate;
import java.util.List;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Inbound controller JSON only. The normal MVC converter still performs binding;
 * provider JSON mappers and response serialization are untouched.
 * Preserve ignored legacy/unknown fields, but do not coerce known field types.
 */
@ControllerAdvice(basePackages="com.careeros.careeros_backend.controller")
public class StrictRequestJsonAdvice extends RequestBodyAdviceAdapter {
    static final int MAX_JSON_BYTES=128*1024;
    private static final String CONTROLLERS="com.careeros.careeros_backend.controller";
    private static final String DTOS="com.careeros.careeros_backend.dto";
    private static final String SERVICES="com.careeros.careeros_backend.service";
    private static final JsonMapper MAPPER=JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();

    @Override public boolean supports(MethodParameter parameter,Type targetType,Class<? extends HttpMessageConverter<?>> converter){
        Class<?> type=parameter.getParameterType();
        return parameter.hasParameterAnnotation(RequestBody.class)&&CONTROLLERS.equals(parameter.getContainingClass().getPackageName())
            && (DTOS.equals(type.getPackageName())||(CONTROLLERS.equals(type.getPackageName())||SERVICES.equals(type.getPackageName()))&&(type.isRecord()||type==com.careeros.careeros_backend.dto.ApplicationRequest.class));
    }

    @Override public HttpInputMessage beforeBodyRead(HttpInputMessage input,MethodParameter parameter,Type type,Class<? extends HttpMessageConverter<?>> converter)throws IOException{
        MediaType mime=input.getHeaders().getContentType();
        if(mime==null||!(MediaType.APPLICATION_JSON.isCompatibleWith(mime)||mime.getSubtype().endsWith("+json")))return input;
        if(input.getHeaders().getContentLength()>MAX_JSON_BYTES)throw tooLarge();
        byte[] bytes=input.getBody().readNBytes(MAX_JSON_BYTES+1);
        if(bytes.length>MAX_JSON_BYTES)throw tooLarge();
        try{
            JsonNode root=MAPPER.readTree(bytes);
            if(root==null||!root.isObject())throw invalid();
            if(parameter.getParameterType()==com.careeros.careeros_backend.service.ResumeBuilderDraft.SaveRequest.class)
                com.careeros.careeros_backend.service.ResumeBuilderDraft.validateRequestShape(root);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.RefinedResumeData.SaveRequest.class)
                com.careeros.careeros_backend.service.RefinedResumeData.validateRequestShape(root);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.dto.ApplicationRequest.class)
                com.careeros.careeros_backend.dto.ApplicationRequest.validateJsonShape(root);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.ApplicationResumeAssociationService.Request.class)
                com.careeros.careeros_backend.service.ApplicationResumeAssociationService.validateRequest(root,false);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.ApplicationResumeAssociationService.RequirementsRequest.class)
                com.careeros.careeros_backend.service.ApplicationResumeAssociationService.validateRequest(root,true);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.InterviewPracticeState.StartRequest.class)
                com.careeros.careeros_backend.service.InterviewPracticeState.validateRequest(root,true);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.InterviewPracticeState.Mutation.class)
                com.careeros.careeros_backend.service.InterviewPracticeState.validateRequest(root,false);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.AiCopilotProtocol.PreviewRequest.class)
                com.careeros.careeros_backend.service.AiCopilotProtocol.validateRequest(root,false);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.AiCopilotProtocol.GenerateRequest.class)
                com.careeros.careeros_backend.service.AiCopilotProtocol.validateRequest(root,true);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.AiThreadService.CreateRequest.class)
                com.careeros.careeros_backend.service.AiThreadService.validateRequest(root,true);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.AiThreadService.EditRequest.class)
                com.careeros.careeros_backend.service.AiThreadService.validateRequest(root,false);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.GuidedPlanData.CreateRequest.class)
                com.careeros.careeros_backend.service.GuidedPlanData.validateRequest(root,true);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.GuidedPlanData.EditRequest.class)
                com.careeros.careeros_backend.service.GuidedPlanData.validateRequest(root,false);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.LocalProgressObservationService.CreateRequest.class)
                com.careeros.careeros_backend.service.LocalProgressObservationService.validateRequest(root);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.HelpFeedbackData.CreateRequest.class)
                com.careeros.careeros_backend.service.HelpFeedbackData.validateRequest(root,true);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.HelpFeedbackData.EditRequest.class)
                com.careeros.careeros_backend.service.HelpFeedbackData.validateRequest(root,false);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.NotificationData.Mutation.class)
                com.careeros.careeros_backend.service.NotificationData.validateRequest(root);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.ProfessionalRecordsData.SaveRequest.class)
                com.careeros.careeros_backend.service.ProfessionalRecordsData.validateRequest(root);
            else if(parameter.getParameterType()==com.careeros.careeros_backend.service.CareerExplorerData.SaveRequest.class)
                com.careeros.careeros_backend.service.CareerExplorerData.validateRequest(root);
            else {
                if(parameter.getParameterType()==com.careeros.careeros_backend.service.HostedBetaAccountService.Signup.class){
                    var legacy=root.get("password");
                    if(legacy!=null&&!legacy.isTextual())throw invalid();
                }
                validateObject(root,parameter.getParameterType());
            }
        }catch(ResponseStatusException known){throw known;}
        catch(RuntimeException malformed){throw invalid();}
        return new HttpInputMessage(){
            @Override public InputStream getBody(){return new ByteArrayInputStream(bytes);}
            @Override public HttpHeaders getHeaders(){return input.getHeaders();}
        };
    }
    private static void validateObject(JsonNode node,Class<?> type){
        if(!node.isObject())throw invalid();
        if(type.isRecord()){
            for(var component:type.getRecordComponents())validate(node.get(component.getName()),component.getGenericType());
        }else{
            for(Field field:type.getDeclaredFields())if(!Modifier.isStatic(field.getModifiers())&&!field.isSynthetic())
                validate(node.get(field.getName()),field.getGenericType());
        }
    }
    private static void validate(JsonNode node,Type type){
        if(node==null||node.isNull())return; // required/optional semantics belong to each service.
        if(type==String.class||type==LocalDate.class){if(!node.isTextual())throw invalid();return;}
        if(type==Boolean.class||type==boolean.class){if(!node.isBoolean())throw invalid();return;}
        if(type==Integer.class||type==int.class){if(!node.isIntegralNumber()||!node.canConvertToInt())throw invalid();return;}
        if(type==Long.class||type==long.class){if(!node.isIntegralNumber()||!node.canConvertToLong())throw invalid();return;}
        if(type instanceof ParameterizedType p&&p.getRawType()==List.class){
            if(!node.isArray())throw invalid();
            for(JsonNode item:node)validate(item,p.getActualTypeArguments()[0]);
        }
        // Released request DTOs currently use those scalar/list types. Do not
        // globally change coercion rules for gated legacy/unrelated provider models.
    }
    private static ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid or incomplete request. Check the submitted fields.");}
    private static ResponseStatusException tooLarge(){return new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,"Request data exceeds the allowed limit.");}
}

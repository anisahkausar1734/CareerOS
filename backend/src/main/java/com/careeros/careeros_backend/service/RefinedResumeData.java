package com.careeros.careeros_backend.service;

import java.util.*;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

/** Exact, bounded approved editable version. No original PDF, notes, listing,
 * profile, provider data, arbitrary style or executable content is accepted. */
public final class RefinedResumeData {
    private RefinedResumeData(){}
    public static final String KIND="REFINED";
    static final int MAX_TEXT=12000;
    static final long MAX_REVISION=1_000_000_000L;
    private static final Set<String> TEMPLATES=Set.of("CLASSIC_ACADEMIC","MODERN","MINIMAL","ORIGINAL","REFERENCE");
    private static final Set<String> FONTS=Set.of("SANS","SERIF","MONO"),HEADINGS=Set.of("LINE","PLAIN","ACCENT");
    private static final Pattern PLACEHOLDER=Pattern.compile("(?i)\\[(?:insert|your |add |describe|feature|specific|result|technology|what)\\b[^\\]\\n]*\\]");
    private static final Set<String> FIELDS=Set.of("operationId","expectedRevision","label","text","template","fontFamily","bodySize","heading","approved");
    public record SaveRequest(String operationId,Long expectedRevision,String label,String text,String template,String fontFamily,Integer bodySize,String heading,Boolean approved){
        @Override public String toString(){return "PrivateRefinementSave[redacted]";}
    }
    public record Content(String text,String template,String fontFamily,int bodySize,String heading){
        @Override public String toString(){return "PrivateRefinementContent[redacted]";}
    }
    public record View(ResumePortfolioService.Metadata metadata,Content content){
        @Override public String toString(){return "PrivateRefinementView[redacted]";}
    }
    public static void validateRequestShape(JsonNode root){
        if(root==null||!root.isObject()||!new HashSet<>(root.propertyNames()).equals(FIELDS))throw invalid();
        for(String field:List.of("label","text","template","fontFamily","heading"))
            if(!root.get(field).isTextual())throw invalid();
        if(!root.get("operationId").isNull()&&!root.get("operationId").isTextual())throw invalid();
        if(!root.get("expectedRevision").isNull()&&(!root.get("expectedRevision").isIntegralNumber()||!root.get("expectedRevision").canConvertToLong()))throw invalid();
        if(!root.get("bodySize").isIntegralNumber()||!root.get("bodySize").canConvertToInt()||!root.get("approved").isBoolean())throw invalid();
    }
    static String label(SaveRequest request){
        if(request==null||request.label()==null||request.label().length()>80||unsupported(request.label(),false))throw invalid();
        String label=PrivateRecordValidation.label(request.label(),80,"Refined version label",false);
        return label==null?"Refined Resume":label;
    }
    static Content content(SaveRequest request){
        if(request==null||!Boolean.TRUE.equals(request.approved()))throw invalid();
        return checked(request.text(),request.template(),request.fontFamily(),request.bodySize(),request.heading(),true);
    }
    static Content checked(String text,String template,String font,Integer size,String heading,boolean rejectPlaceholders){
        if(text==null||text.isBlank()||text.length()>MAX_TEXT||unsupported(text,true)||text.codePoints().noneMatch(Character::isLetterOrDigit)||
           rejectPlaceholders&&PLACEHOLDER.matcher(text).find()||template==null||!TEMPLATES.contains(template)||font==null||!FONTS.contains(font)||
           size==null||size<10||size>13||heading==null||!HEADINGS.contains(heading))throw invalid();
        // Built-in templates have fixed style; unused values do not make distinct versions.
        if(!Set.of("ORIGINAL","REFERENCE").contains(template))return new Content(text,template,"SANS",11,"LINE");
        return new Content(text,template,font,size,heading);
    }
    static boolean validRevision(Long value){return value!=null&&value>=1&&value<=MAX_REVISION;}
    private static boolean unsupported(String value,boolean multiline){return value.codePoints().anyMatch(c->
        Character.isISOControl(c)&&!(multiline&&(c=='\n'||c=='\r'||c=='\t'))||Character.getType(c)==Character.FORMAT||(c>=0xD800&&c<=0xDFFF));}
    static ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter an approved, complete editable Resume and valid saved version details.");}
}

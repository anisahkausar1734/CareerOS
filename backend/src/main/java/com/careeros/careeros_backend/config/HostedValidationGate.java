package com.careeros.careeros_backend.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.*;
import java.time.Instant;

/** Positive allowlists for a strictly separate validation instance. No ordinary
 * hosted pilot endpoint is expanded; both raw route and resolved handler must match. */
final class HostedValidationGate {
    private static final Map<String,Set<String>> COMMON=Map.of(
        "GET",Set.of("/api/hosted-validation/capabilities","/api/auth/csrf","/api/auth/me"),
        "POST",Set.of("/api/auth/login","/api/auth/logout"));
    private static final Set<String> MAIL_POST=Set.of("/api/auth/signup","/api/auth/verification/request","/api/auth/verification/confirm","/api/auth/password/reset/request","/api/auth/password/reset/confirm","/api/auth/password/change");
    private static final Set<String> MAIL_METHODS=Set.of("signup","requestVerification","confirmVerification","requestReset","confirmReset","changePassword");
    private static final Set<String> AUTH_METHODS=Set.of("csrf","me","login");
    private static long failedMinute=-1;
    private static int failed;
    private HostedValidationGate(){}
    private static synchronized int rejectAccess(){
        long minute=Instant.now().getEpochSecond()/60;
        if(minute!=failedMinute){failedMinute=minute;failed=0;}
        if(failed<20){failed++;return 403;}
        return 429;
    }
    static boolean allowRequest(HostedValidationPolicy v,HttpServletRequest req,HttpServletResponse res){
        res.setHeader("Cache-Control","no-store");
        if(!v.active()){res.setStatus(403);return false;}
        String method=req.getMethod(),path=req.getRequestURI();
        // Only this blank console and its ordinary static assets are publicly
        // retrievable. Account data and actions require explicit private access.
        if("GET".equals(method)&&(Set.of("/hosted-validation","/index.html","/favicon.svg","/favicon.ico","/icons.svg").contains(path)||path.startsWith("/assets/")))return true;
        if(!path.startsWith("/api/")||req.getQueryString()!=null){res.setStatus(403);return false;}
        var values=req.getHeaders(HostedValidationPolicy.HEADER);
        if(values==null||!values.hasMoreElements()){res.setStatus(rejectAccess());return false;}
        String token=values.nextElement();
        if(values.hasMoreElements()||!v.accepts(token)){res.setStatus(rejectAccess());return false;}
        boolean allowed=COMMON.getOrDefault(method,Set.of()).contains(path);
        if(v.mail()&&"POST".equals(method)&&MAIL_POST.contains(path))allowed=true;
        if(v.integration()){
            if("jsearch".equals(v.provider())&&"POST".equals(method)&&Set.of("/api/jobs/search","/api/internships/search").contains(path))allowed=true;
            if("github".equals(v.provider())&&"POST".equals(method)&&"/api/project-evidence/analyze".equals(path))allowed=true;
            if("groq".equals(v.provider())&&(("GET".equals(method)&&Set.of("/api/ai/copilot/status","/api/ai/copilot/results").contains(path))||
                ("POST".equals(method)&&Set.of("/api/ai/copilot/preview","/api/ai/copilot/generate").contains(path))))allowed=true;
        }
        if(!allowed){res.setStatus(403);return false;}
        if("POST".equals(method)&&!"/api/auth/logout".equals(path)){
            // Small fixed JSON fixtures only. Reject large declared lengths and
            // ambiguous content types; BodyGate also bounds actual bytes even
            // when the trusted edge uses chunked transfer without a length.
            long bytes=req.getContentLengthLong();String type=req.getContentType();
            if(bytes==0||bytes>8192||type==null||!type.toLowerCase(Locale.ROOT).matches("application/json(?:;\\s*charset=utf-8)?")){res.setStatus(400);return false;}
        }
        return true;
    }
    static boolean allowMethod(HostedValidationPolicy v,String controller,String method){
        if(!v.active())return false;
        if("HostedValidationController".equals(controller))return "capabilities".equals(method);
        if("AuthController".equals(controller))return AUTH_METHODS.contains(method)||v.mail()&&MAIL_METHODS.contains(method);
        if(!v.integration())return false;
        return switch(v.provider()){
            case "jsearch"->("JobRecommendationController".equals(controller)&&"searchJobs".equals(method))||("InternshipController".equals(controller)&&"search".equals(method));
            case "github"->"PublicRepositoryEvidenceController".equals(controller)&&"analyzePublic".equals(method);
            case "groq"->"CentralAiController".equals(controller)&&Set.of("status","preview","generate","results").contains(method);
            default->false;
        };
    }
}

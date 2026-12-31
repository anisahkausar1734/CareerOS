package com.careeros.careeros_backend.config;

import jakarta.servlet.http.*;
import java.util.*;

final class HostedBetaGate {
    static final Set<String> READ=Set.of("/api/beta/status","/api/auth/csrf","/api/auth/me","/api/beta/profile","/api/career/skill-gap/me","/api/roadmap/me","/api/resources/me","/api/privacy/export");
    static final Set<String> POST=Set.of("/api/beta/signup","/api/auth/login","/api/auth/logout","/api/auth/verification/request","/api/auth/verification/confirm","/api/auth/password/reset/request","/api/auth/password/reset/confirm","/api/auth/password/change","/api/beta/profile","/api/roadmap/me/progress","/api/copilot/me","/api/beta/withdraw");
    // Keep a distinct positive allowlist even for controllers shared by local and pilot.
    static final Map<String,Set<String>> METHODS=Map.of(
        "HostedBetaController",Set.of("status","signup","withdraw"),
        "HostedBetaProfileController",Set.of("getOwn","saveOwn","editOwn"),
        "AuthController",Set.of("csrf","me","login","requestVerification","confirmVerification","requestReset","confirmReset","changePassword"),
        "SkillGapController",Set.of("getOwnSkillGap"),
        "LocalRoadmapController",Set.of("getOwnRoadmap","updateOwnProgress"),
        "LearningResourceController",Set.of("getOwnResources"),
        "LocalCareerCopilotController",Set.of("askOwn"),
        "PrivacyController",Set.of("exportOwn"));
    private HostedBetaGate(){}
    static boolean allowRequest(HostedBetaPolicy beta,HttpServletRequest req,HttpServletResponse res){
        res.setHeader("Cache-Control","no-store");
        String path=req.getRequestURI(),method=req.getMethod();
        if(!beta.active()){res.setStatus(403);return false;}
        if("GET".equals(method)&&"/".equals(path)){res.setStatus(302);res.setHeader("Location","/beta");return false;}
        if("GET".equals(method)&&(Set.of("/beta","/index.html","/favicon.svg","/favicon-dark.svg","/favicon.ico","/icons.svg").contains(path)||path.startsWith("/assets/")))return true;
        if(req.getQueryString()!=null){res.setStatus(403);return false;}
        boolean allowed=("GET".equals(method)&&READ.contains(path))||("POST".equals(method)&&POST.contains(path))||("PUT".equals(method)&&"/api/beta/profile".equals(path));
        if(!allowed){res.setStatus(403);return false;}
        if(("POST".equals(method)||"PUT".equals(method))&&!"/api/auth/logout".equals(path)){
            long bytes=req.getContentLengthLong();String type=req.getContentType();
            if(bytes==0||bytes>8192||type==null||!type.toLowerCase(Locale.ROOT).matches("application/json(?:;\\s*charset=utf-8)?")){res.setStatus(400);return false;}
        }
        return true;
    }
    static boolean allowMethod(HostedBetaPolicy beta,String controller,String method){return beta.active()&&METHODS.getOrDefault(controller,Set.of()).contains(method);}
}

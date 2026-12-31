package com.careeros.careeros_backend.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.Set;

/** Do not derive trust from Forwarded or X-Forwarded-* headers. Render edge terminates HTTPS. */
final class HostedPilotRequestFilter extends OncePerRequestFilter {
    private static final Set<String> CLOSED_AUTH=Set.of("/api/auth/signup","/api/auth/verification/request","/api/auth/verification/confirm","/api/auth/password/reset/request","/api/auth/password/reset/confirm");
    private final HostedPilotPolicy policy;
    private final FullInviteStartupReadiness fullReady;
    HostedPilotRequestFilter(HostedPilotPolicy policy){this(policy,new FullInviteStartupReadiness());}
    HostedPilotRequestFilter(HostedPilotPolicy policy,FullInviteStartupReadiness fullReady){this.policy=policy;this.fullReady=fullReady;}
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain next)throws ServletException,IOException {
        String path=request.getRequestURI(),method=request.getMethod();
        if (Set.of("/healthz","/readyz").contains(path)&&("GET".equals(method)||"HEAD".equals(method))) { next.doFilter(request,response);return; }
        // No public deployment fallback based on forwarded host/proto. Platform edge must enforce HTTPS.
        if(!policy.host().equalsIgnoreCase(request.getHeader("Host"))) {response.setStatus(421);return;}
        String origin=request.getHeader("Origin");
        if(origin!=null&&!policy.origin().equals(origin)){response.setStatus(403);return;}
        if("cross-site".equalsIgnoreCase(request.getHeader("Sec-Fetch-Site"))&&path.startsWith("/api/")){response.setStatus(403);return;}
        // Origin validation applies to every unsafe method, even an encoded route alias.
        if(!Set.of("GET","HEAD","OPTIONS").contains(method)&&!policy.origin().equals(origin)){response.setStatus(403);return;}
        if(policy.beta().enabled()){
            if(policy.beta().full()&&!fullReady.ready()){response.setHeader("Cache-Control","no-store");response.setStatus(503);return;}
            if(!(policy.beta().full()?HostedFullInviteGate.allowRequest(policy.beta(),request,response):HostedBetaGate.allowRequest(policy.beta(),request,response)))return;
            next.doFilter(request,response);return;
        }
        if(policy.validation().enabled()){
            if(!HostedValidationGate.allowRequest(policy.validation(),request,response))return;
            next.doFilter(request,response);return;
        }
        if(path.startsWith("/api/")) {
            response.setHeader("Cache-Control","no-store");
            if(path.equals("/api/help-feedback/me")||path.startsWith("/api/help-feedback/me/")||path.equals("/api/notifications/me")||path.startsWith("/api/notifications/me/")||path.equals("/api/professional-records/me")||path.startsWith("/api/professional-records/me/")||path.equals("/api/career-explorer/saved")||path.startsWith("/api/career-explorer/saved/")||path.equals("/api/career-progress/current")||path.equals("/api/career-progress/snapshots")||path.startsWith("/api/career-progress/snapshots/")||path.equals("/api/copilot/plans")||path.startsWith("/api/copilot/plans/")||(path.startsWith("/api/ai/copilot/")&&!path.equals("/api/ai/copilot/status"))||path.equals("/api/interview-practice/sessions")||path.startsWith("/api/interview-practice/sessions/")||(path.startsWith("/api/applications/")&&(path.contains("/resume-association")||path.endsWith("/requirements")))||CLOSED_AUTH.contains(path)||path.startsWith("/api/jobs/")||path.startsWith("/api/internships/")||
                path.equals("/api/resume-builder")||path.startsWith("/api/resume-builder/")||path.equals("/api/resume-portfolio")||path.startsWith("/api/resume-portfolio/")||path.startsWith("/api/project-evidence/")||path.startsWith("/api/privacy/")||"/api/resumes/upload".equals(path)||"/api/resume-analysis/preview".equals(path)||path.startsWith("/api/resume-analysis/preview/")) {
                response.setStatus(403);return;
            }
        }
        next.doFilter(request,response);
    }
}

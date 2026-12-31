package com.careeros.careeros_backend.config;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.function.LongSupplier;
import org.springframework.web.filter.OncePerRequestFilter;

/** Local process-only bounds for the expensive PDF preview and version upload. No identifiers,
 * document content or account records are retained in this limiter. */
final class ResumePreviewAdmission {
    static final String PATH="/api/resume-analysis/preview";
    static final int MAX_PER_MINUTE=12,MAX_PRIMARY_PER_MINUTE=24;
    private static final long WINDOW=Duration.ofMinutes(1).toNanos();
    private ResumePreviewAdmission(){}
    private static boolean primary(HttpServletRequest r){return "/api/resumes/upload".equals(r.getRequestURI())||"/api/resumes/upload".equals(r.getServletPath());}
    private static boolean additional(HttpServletRequest r){return "/api/resume-portfolio".equals(r.getRequestURI())||"/api/resume-portfolio".equals(r.getServletPath());}
    private static boolean editable(String path){return (PATH+"/editable").equals(path)||(PATH+"/editable-saved").equals(path);}
    private static boolean preview(HttpServletRequest r){
        return "POST".equals(r.getMethod())&&(PATH.equals(r.getRequestURI())||PATH.equals(r.getServletPath())||editable(r.getRequestURI())||editable(r.getServletPath())||additional(r)||primary(r));
    }
    static final class Early extends OncePerRequestFilter {
        private final boolean closed,primaryClosed,fullInvite;
        Early(boolean closed){this(closed,closed);}
        Early(boolean closed,boolean primaryClosed){this(closed,primaryClosed,false);}
        Early(boolean closed,boolean primaryClosed,boolean fullInvite){this.closed=closed;this.primaryClosed=primaryClosed;this.fullInvite=fullInvite;}
        @Override protected boolean shouldNotFilter(HttpServletRequest r){return !preview(r);}
        @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)throws IOException,ServletException{
            res.setHeader("Cache-Control","no-store");
            // Deny isolated/hosted modes and missing header BEFORE multipart parameter
            // resolution. Spring Security still verifies the actual CSRF token.
            boolean ownUpload=primary(req)||additional(req);
            boolean saved= (PATH+"/editable-saved").equals(req.getRequestURI()) || (PATH+"/editable-saved").equals(req.getServletPath());
            boolean allowedFull=fullInvite&&(saved||(ownUpload&&HostedFullInviteGate.consent(req)));
            if(((primary(req)?primaryClosed:closed)&&!allowedFull)||req.getHeader("X-CSRF-TOKEN")==null||req.getHeader("X-CSRF-TOKEN").isBlank()){res.setStatus(403);return;}
            if(req.getContentLengthLong()>3L*1024*1024){res.setStatus(400);return;}
            chain.doFilter(req,res);
        }
    }
    static final class Limit extends OncePerRequestFilter {
        private final Semaphore permit=new Semaphore(1);
        private final LongSupplier clock;
        private long start;private int used,additionalUsed,editableUsed,primaryUsed;
        Limit(){this(System::nanoTime);}
        Limit(LongSupplier clock){this.clock=clock;start=clock.getAsLong();}
        private synchronized boolean admit(boolean additional,boolean editable,boolean primary){
            long now=clock.getAsLong();
            if(now-start>=WINDOW){start=now;used=0;additionalUsed=0;editableUsed=0;primaryUsed=0;}
            // Separate fixed windows (12/min each), same single parser permit.
            if(primary){if(primaryUsed>=MAX_PRIMARY_PER_MINUTE)return false;primaryUsed++;}
            else if(editable){if(editableUsed>=MAX_PER_MINUTE)return false;editableUsed++;}
            else if(additional){if(additionalUsed>=MAX_PER_MINUTE)return false;additionalUsed++;}
            else {if(used>=MAX_PER_MINUTE)return false;used++;}
            return true;
        }
        @Override protected boolean shouldNotFilter(HttpServletRequest r){return !preview(r);}
        @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)throws IOException,ServletException{
            res.setHeader("Cache-Control","no-store");
            if(!permit.tryAcquire()){res.setStatus(503);res.setHeader("Retry-After","1");return;}
            try{
                if(!admit(additional(req),editable(req.getRequestURI())||editable(req.getServletPath()),primary(req))){res.setStatus(429);res.setHeader("Retry-After","60");return;}
                chain.doFilter(req,res);
            }finally{permit.release();}
        }
    }
}

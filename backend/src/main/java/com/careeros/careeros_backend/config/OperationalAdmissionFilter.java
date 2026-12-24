package com.careeros.careeros_backend.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;
import java.time.Duration;
import java.util.logging.Logger;

/** Opt-in process-local admission. No IP, route parameters, credentials or session
 * identifiers are retained; no spoofable forwarding header is used. Not an edge DDoS control. */
final class OperationalAdmissionFilter extends OncePerRequestFilter {
    private static final long WINDOW=Duration.ofMinutes(1).toNanos();
    private static final Logger LOG=Logger.getLogger(OperationalAdmissionFilter.class.getName());
    private final Semaphore permits;
    private final int newSessions;
    private final boolean summary;
    private final LongSupplier clock;
    private long windowStart;private int created;
    private final AtomicLong requests=new AtomicLong(),busy=new AtomicLong(),csrfLimited=new AtomicLong(),serverErrors=new AtomicLong();
    OperationalAdmissionFilter(int maximum,int newSessions,boolean summary){this(maximum,newSessions,summary,System::nanoTime);}
    OperationalAdmissionFilter(int maximum,int newSessions,boolean summary,LongSupplier clock){
        if(maximum<2||maximum>8||newSessions<5||newSessions>60)throw new IllegalStateException("Invalid bounded operational admission settings");
        permits=new Semaphore(maximum);this.newSessions=newSessions;this.summary=summary;this.clock=clock;windowStart=clock.getAsLong();
    }
    private synchronized boolean admitSession(){
        long now=clock.getAsLong();
        if(now-windowStart>=WINDOW){windowStart=now;created=0;}
        if(created>=newSessions)return false;
        created++;return true;
    }
    @Override protected boolean shouldNotFilter(HttpServletRequest request){return !request.getRequestURI().startsWith("/api/");}
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)throws IOException,ServletException{
        long count=requests.incrementAndGet();
        boolean acquired=permits.tryAcquire();
        try{
            if(!acquired){busy.incrementAndGet();reject(res,503,"1");return;}
            // Before deferred CSRF token materialization. Conservative process-wide cap for cookie-less/invalid-session requests.
            if("GET".equals(req.getMethod())&&"/api/auth/csrf".equals(req.getRequestURI())&&req.getSession(false)==null&&!admitSession()){
                csrfLimited.incrementAndGet();reject(res,429,"60");return;
            }
            chain.doFilter(req,res);
            if(res.getStatus()>=500)serverErrors.incrementAndGet();
        } finally{
            if(acquired)permits.release();
            if(summary&&count%100==0)LOG.info("CAREEROS_OPS requests="+count+" busy="+busy.get()+" csrf_limited="+csrfLimited.get()+" server_errors="+serverErrors.get());
        }
    }
    private static void reject(HttpServletResponse response,int status,String retry)throws IOException{
        response.setStatus(status);response.setHeader("Cache-Control","no-store");response.setHeader("Retry-After",retry);
        response.setContentType("text/plain");response.getWriter().write("unavailable");
    }
}

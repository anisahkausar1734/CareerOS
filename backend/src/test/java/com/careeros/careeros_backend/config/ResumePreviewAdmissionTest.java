package com.careeros.careeros_backend.config;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;
class ResumePreviewAdmissionTest {
    private MockHttpServletRequest request(boolean header){
        var req=new MockHttpServletRequest("POST",ResumePreviewAdmission.PATH){
            @Override public String getParameter(String name){throw new AssertionError("Multipart must not be read by admission");}
        };
        if(header)req.addHeader("X-CSRF-TOKEN","fictional");return req;
    }
    @Test void blockedModesAndMissingHeaderRejectBeforeMultipartAccess()throws Exception{
        var denied=new MockHttpServletResponse();
        new ResumePreviewAdmission.Early(true).doFilter(request(true),denied,(req,res)->fail("Closed mode reached parser"));
        assertEquals(403,denied.getStatus());assertEquals("no-store",denied.getHeader("Cache-Control"));
        var noHeader=new MockHttpServletResponse();
        new ResumePreviewAdmission.Early(false).doFilter(request(false),noHeader,(req,res)->fail("Missing CSRF header reached parser"));
        assertEquals(403,noHeader.getStatus());
    }
    @Test void additionalUploadClosedBeforeMultipartParsing()throws Exception{
        var req=new MockHttpServletRequest("POST","/api/resume-portfolio"){
            @Override public String getParameter(String name){throw new AssertionError("Multipart parsed too soon");}
        };
        req.addHeader("X-CSRF-TOKEN","fixture");
        var response=new MockHttpServletResponse();
        new ResumePreviewAdmission.Early(true).doFilter(req,response,(r,s)->fail("Portfolio upload in closed mode"));
        assertEquals(403,response.getStatus());assertEquals("no-store",response.getHeader("Cache-Control"));
    }
    @Test void editablePathsBlockedBeforeParsingAndShareSinglePermit()throws Exception{
        for(String path:new String[]{ResumePreviewAdmission.PATH+"/editable",ResumePreviewAdmission.PATH+"/editable-saved"}){
            var req=new MockHttpServletRequest("POST",path);req.addHeader("X-CSRF-TOKEN","fixture");
            var denied=new MockHttpServletResponse();new ResumePreviewAdmission.Early(true).doFilter(req,denied,(r,s)->fail("Closed editable reached parser"));assertEquals(403,denied.getStatus());
        }
    }
    @Test void primaryUploadUsesOwnBudgetSharedPermitAndPrivacyValidationException()throws Exception{
        java.util.function.Supplier<MockHttpServletRequest> primary=()->{
            var req=new MockHttpServletRequest("POST","/api/resumes/upload");req.addHeader("X-CSRF-TOKEN","fixture");return req;
        };
        var denied=new MockHttpServletResponse();new ResumePreviewAdmission.Early(true,true).doFilter(primary.get(),denied,(r,s)->fail("Closed primary upload reached parser"));assertEquals(403,denied.getStatus());
        var allowed=new MockHttpServletResponse();new ResumePreviewAdmission.Early(true,false).doFilter(primary.get(),allowed,(r,s)->{});assertEquals(200,allowed.getStatus());
        // In the disposable privacy-validation shell only the primary route is admitted.
        var previewDenied=new MockHttpServletResponse();new ResumePreviewAdmission.Early(true,false).doFilter(request(true),previewDenied,(r,s)->fail("Preview in privacy validation"));assertEquals(403,previewDenied.getStatus());
        var missing=new MockHttpServletRequest("POST","/api/resumes/upload");var noHeader=new MockHttpServletResponse();new ResumePreviewAdmission.Early(false,false).doFilter(missing,noHeader,(r,s)->fail("Primary without CSRF header"));assertEquals(403,noHeader.getStatus());
        AtomicLong clock=new AtomicLong();var gate=new ResumePreviewAdmission.Limit(clock::get);
        for(int i=0;i<ResumePreviewAdmission.MAX_PRIMARY_PER_MINUTE;i++){
            var response=new MockHttpServletResponse();gate.doFilter(primary.get(),response,(r,s)->{
                var other=new MockHttpServletResponse();gate.doFilter(request(true),other,(x,y)->fail("Concurrent parser admitted"));assertEquals(503,other.getStatus());
            });assertEquals(200,response.getStatus());
        }
        var limited=new MockHttpServletResponse();gate.doFilter(primary.get(),limited,(r,s)->fail("Primary budget exceeded"));assertEquals(429,limited.getStatus());
        var independent=new MockHttpServletResponse();gate.doFilter(request(true),independent,(r,s)->{});assertEquals(200,independent.getStatus());
        clock.addAndGet(Duration.ofMinutes(1).toNanos());var reset=new MockHttpServletResponse();gate.doFilter(primary.get(),reset,(r,s)->{});assertEquals(200,reset.getStatus());
    }
    @Test void processWideLimitAndSingleConcurrentPreviewAreBounded()throws Exception{
        AtomicLong clock=new AtomicLong();var gate=new ResumePreviewAdmission.Limit(clock::get);
        for(int i=0;i<ResumePreviewAdmission.MAX_PER_MINUTE;i++){
            var response=new MockHttpServletResponse();
            gate.doFilter(request(true),response,(req,res)->{
                var nested=new MockHttpServletResponse();
                gate.doFilter(request(true),nested,(r,s)->fail("Second concurrent preview admitted"));
                assertEquals(503,nested.getStatus());
            });
            assertEquals(200,response.getStatus());
        }
        var limited=new MockHttpServletResponse();gate.doFilter(request(true),limited,(r,s)->fail("Budget exceeded"));
        assertEquals(429,limited.getStatus());assertEquals("60",limited.getHeader("Retry-After"));
        clock.addAndGet(Duration.ofMinutes(1).toNanos());
        var reset=new MockHttpServletResponse();gate.doFilter(request(true),reset,(r,s)->{});
        assertEquals(200,reset.getStatus());
    }
}

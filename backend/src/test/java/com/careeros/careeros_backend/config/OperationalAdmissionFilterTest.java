package com.careeros.careeros_backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;

class OperationalAdmissionFilterTest {
    @Test void fixedSessionCapCannotBeBypassedWithForwardedHeaders() throws Exception{
        var time=new AtomicLong();var filter=new OperationalAdmissionFilter(2,5,false,time::get);
        for(int i=0;i<5;i++){
            var request=new MockHttpServletRequest("GET","/api/auth/csrf");
            request.addHeader("X-Forwarded-For","192.0.2."+i);
            var response=new MockHttpServletResponse();
            filter.doFilter(request,response,(req,res)->((jakarta.servlet.http.HttpServletRequest)req).getSession());
            assertEquals(200,response.getStatus());assertNotNull(request.getSession(false));
        }
        var request=new MockHttpServletRequest("GET","/api/auth/csrf");request.addHeader("Forwarded","for=198.51.100.8");
        var response=new MockHttpServletResponse();
        filter.doFilter(request,response,(req,res)->fail("no session should be created"));
        assertEquals(429,response.getStatus());assertNull(request.getSession(false));
        assertEquals("unavailable",response.getContentAsString());assertEquals("no-store",response.getHeader("Cache-Control"));
        request.getSession();filter.doFilter(request,new MockHttpServletResponse(),(req,res)->{});
        time.set(Duration.ofMinutes(1).toNanos());
        var fresh=new MockHttpServletRequest("GET","/api/auth/csrf");var ok=new MockHttpServletResponse();
        filter.doFilter(fresh,ok,(req,res)->{});assertEquals(200,ok.getStatus());
    }
    @Test void concurrentAdmissionReturnsImmediatelyAndReleasesPermits() throws Exception{
        var filter=new OperationalAdmissionFilter(2,5,false);
        var entered=new CountDownLatch(2);var release=new CountDownLatch(1);
        var workers=Executors.newFixedThreadPool(2);
        try{
            for(int i=0;i<2;i++)workers.submit(()->{
                try{filter.doFilter(new MockHttpServletRequest("GET","/api/profile"),new MockHttpServletResponse(),(req,res)->{
                    entered.countDown();try{release.await(3,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}
                });}catch(Exception ex){throw new RuntimeException(ex);}
            });
            try{
                assertTrue(entered.await(3,TimeUnit.SECONDS));
                var blocked=new MockHttpServletResponse();
                filter.doFilter(new MockHttpServletRequest("GET","/api/profile"),blocked,(req,res)->fail("no capacity"));
                assertEquals(503,blocked.getStatus());assertEquals("1",blocked.getHeader("Retry-After"));
                var health=new MockHttpServletResponse();
                filter.doFilter(new MockHttpServletRequest("GET","/healthz"),health,(req,res)->{});
                assertEquals(200,health.getStatus());
            }finally{release.countDown();}
        }finally{workers.shutdown();assertTrue(workers.awaitTermination(4,TimeUnit.SECONDS));}
        var ok=new MockHttpServletResponse();
        filter.doFilter(new MockHttpServletRequest("GET","/api/profile"),ok,(req,res)->{});
        assertEquals(200,ok.getStatus());
    }
}

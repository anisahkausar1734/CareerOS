package com.careeros.careeros_backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import jakarta.servlet.FilterChain;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;

class HostedPilotPolicyTest {
    private static final String HOST="careeros-fictional.onrender.com";
    private static final String ORIGIN="https://"+HOST;
    private static MockEnvironment valid(){
        MockEnvironment e=new MockEnvironment().withProperty("careeros.hosted-pilot.enabled","true")
            .withProperty("careeros.hosted-pilot.synthetic-ack","true")
            .withProperty("server.address","0.0.0.0")
            .withProperty("server.servlet.session.cookie.secure","true")
            .withProperty("server.servlet.session.cookie.http-only","true")
            .withProperty("server.servlet.session.cookie.same-site","lax")
            .withProperty("server.forward-headers-strategy","none")
            .withProperty("careeros.hosted-pilot.origin",ORIGIN)
            .withProperty("RENDER_EXTERNAL_URL",ORIGIN)
            .withProperty("careeros.hosted-pilot.emails","pilot@example.test")
            .withProperty("spring.data.mongodb.uri","mongodb+srv://synthetic:test@cluster.example.mongodb.net/careeros_hosted_synthetic_test?tls=true");
        e.setActiveProfiles("hosted-pilot");return e;
    }
    @Test void defaultOffAndExplicitConsentRequired(){
        assertFalse(HostedPilotPolicy.from(new MockEnvironment()).enabled());
        assertEquals(ORIGIN,HostedPilotPolicy.from(valid()).origin());
        for(String key:new String[]{"careeros.hosted-pilot.synthetic-ack","server.servlet.session.cookie.secure"})
            assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid().withProperty(key,"false")));
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid().withProperty("careeros.auth.allow-unverified-local","true")));
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid().withProperty("careeros.auth.mailpit-enabled","true")));
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid().withProperty("careeros.privacy.single-instance-erase","true")));
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid().withProperty("server.servlet.session.cookie.http-only","false")));
    }
    @Test void releaseModesAreExplicitAndPublicModesCannotBeEnabled(){
        assertFalse(HostedPilotPolicy.from(new MockEnvironment().withProperty("careeros.release.mode","local")).enabled());
        assertTrue(HostedPilotPolicy.from(valid().withProperty("careeros.release.mode","hosted-synthetic")).enabled());
        for(String mode:new String[]{"production","public","real-student","hosted-synthetic","unknown",""})
            assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(new MockEnvironment().withProperty("careeros.release.mode",mode)));
        for(String mode:new String[]{"production","public","real-students","local"})
            assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid().withProperty("careeros.release.mode",mode)));
        for(String profile:new String[]{"prod","production","public","real-student","real-students-staging"}){
            MockEnvironment e=valid();e.addActiveProfile(profile);
            assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(e));
        }
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(new MockEnvironment().withProperty("careeros.production.enabled","true")));
        MockEnvironment e=new MockEnvironment();e.setActiveProfiles("hosted-pilot");
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(e));
    }
    @Test void mailValidationMustHaveLocalExplicitProfileAndFlag(){
        MockEnvironment mail=new MockEnvironment().withProperty("careeros.mail-validation.enabled","true")
                .withProperty("careeros.release.mode","mail-validation");
        mail.setActiveProfiles("mail-validation");
        assertFalse(HostedPilotPolicy.from(mail).enabled());
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(mail.withProperty("server.address","0.0.0.0")));
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(new MockEnvironment().withProperty("careeros.mail-validation.enabled","true")));
        MockEnvironment noFlag=new MockEnvironment();noFlag.setActiveProfiles("mail-validation");
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(noFlag));
        MockEnvironment hosted=valid().withProperty("careeros.mail-validation.enabled","true");hosted.addActiveProfile("mail-validation");
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(hosted));
    }
    @Test void unsafeCookieAndIdleTimeoutOverridesFailClosed(){
        for(var setting:java.util.Map.ofEntries(
            java.util.Map.entry("server.servlet.session.cookie.name","SESSION"),
            java.util.Map.entry("server.servlet.session.persistent","true"),
            java.util.Map.entry("server.servlet.session.cookie.http-only","false"),
            java.util.Map.entry("server.servlet.session.cookie.same-site","none"),
            java.util.Map.entry("server.servlet.session.cookie.domain","example.test"),
            java.util.Map.entry("server.servlet.session.cookie.path","/api"),
            java.util.Map.entry("server.servlet.context-path","/app"),
            java.util.Map.entry("server.servlet.session.tracking-modes","cookie,url"),
            java.util.Map.entry("server.servlet.session.tracking-modes[0]","url"),
            java.util.Map.entry("server.servlet.session.tracking-modes[1]","url"),
            java.util.Map.entry("server.servlet.session.cookie.max-age","30m"),
            java.util.Map.entry("server.servlet.session.timeout","8h")).entrySet()){
            assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid().withProperty(setting.getKey(),setting.getValue())),setting.getKey());
            assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(new MockEnvironment().withProperty(setting.getKey(),setting.getValue())),setting.getKey());
        }
        assertTrue(HostedPilotPolicy.from(valid().withProperty("server.servlet.session.timeout","20m")).enabled());
        assertFalse(HostedPilotPolicy.from(new MockEnvironment().withProperty("server.servlet.session.timeout","PT30M")).enabled());
    }
    @Test void operationalOverridesRemainBoundedAndForwardedHeadersDenied(){
        for(var kv:java.util.Map.of("server.forward-headers-strategy","native","server.tomcat.remoteip.remote-ip-header","X-Forwarded-For","spring.mvc.log-request-details","true","server.tomcat.accesslog.enabled","true","server.error.include-message","always").entrySet())
            assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid().withProperty(kv.getKey(),kv.getValue())));
        var missing=valid().withProperty("careeros.ops.admission-enabled","true");
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(missing));
        for(String duration:new String[]{"0","999","10001","bogus"})
            assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid().withProperty("spring.data.mongodb.uri","mongodb+srv://synthetic:test@cluster.example.mongodb.net/careeros_hosted_synthetic_test?tls=true&timeoutMS="+duration)));
        assertTrue(HostedPilotPolicy.from(valid().withProperty("careeros.ops.admission-enabled","true").withProperty("spring.data.mongodb.uri","mongodb+srv://synthetic:test@cluster.example.mongodb.net/careeros_hosted_synthetic_test?tls=true&timeoutMS=5000")).enabled());
    }
    @Test void rejectWrongOriginRealEmailOrWrongDb(){
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid().withProperty("careeros.hosted-pilot.origin","https://wrong.onrender.com")));
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid().withProperty("careeros.hosted-pilot.emails","someone@real-domain.example")));
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid().withProperty("spring.data.mongodb.uri","mongodb+srv://fake:fiction@cluster.example.mongodb.net/careeros_staging")));
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid().withProperty("spring.data.mongodb.uri","mongodb+srv://fake:fiction@cluster.example.mongodb.net/careeros_hosted_synthetic_test?tls=false")));
        for(String prefix:java.util.List.of("spring.mongodb.","spring.data.mongodb."))
            for(String option:java.util.List.of("database","host","port","username","password","authentication-database"))
                assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid().withProperty(prefix+option,"synthetic-invalid-override")));
    }
    @Test void hostedAccountsMustBeVerifiedReservedAndExplicitlyAllowlisted(){
        var policy=new com.careeros.careeros_backend.security.LocalAccountPolicy("0.0.0.0",false,"");
        org.springframework.test.util.ReflectionTestUtils.setField(policy,"hostedPilot",true);
        org.springframework.test.util.ReflectionTestUtils.setField(policy,"hostedEmails","pilot@example.test");
        var user=com.careeros.careeros_backend.model.User.builder().email("pilot@example.test").isEmailVerified(true).build();
        assertTrue(policy.permits(user));
        user.setIsEmailVerified(false);assertFalse(policy.permits(user));
        user.setIsEmailVerified(true);user.setEmail("another@example.test");assertFalse(policy.permits(user));
        user.setEmail("real@real-domain.example");assertFalse(policy.permits(user));
    }
    private int apply(String method,String path,String host,String origin) throws Exception {
        MockHttpServletRequest req=new MockHttpServletRequest(method,path);MockHttpServletResponse res=new MockHttpServletResponse();
        if(host!=null)req.addHeader("Host",host);if(origin!=null)req.addHeader("Origin",origin);
        req.addHeader("X-Forwarded-Host",HOST);req.addHeader("X-Forwarded-Proto","https");
        AtomicBoolean allowed=new AtomicBoolean();
        FilterChain downstream=(r,s)->allowed.set(true);
        new HostedPilotRequestFilter(HostedPilotPolicy.from(valid())).doFilter(req,res,downstream);
        if(allowed.get())return 200;
        return res.getStatus();
    }
    @Test void hostOriginAndClosedEndpoints()throws Exception {
        assertEquals(421,apply("GET","/dashboard","wrong.example.test",null));
        assertEquals(403,apply("GET","/api/auth/csrf",HOST,"https://wrong.example.test"));
        assertEquals(403,apply("POST","/api/auth/login",HOST,null));
        assertEquals(200,apply("POST","/api/auth/login",HOST,ORIGIN));
        for(String path:new String[]{"/api/auth/signup","/api/auth/password/reset/request","/api/auth/password/reset/confirm","/api/auth/verification/confirm","/api/jobs/search","/api/project-evidence/analyze","/api/privacy/erase","/api/resumes/upload"})
            assertEquals(403,apply("POST",path,HOST,ORIGIN));
        assertEquals(200,apply("GET","/healthz",null,null));
    }
}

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
    @Test void associationAndRequirementsEndpointsAreClosedByBothHostedGates()throws Exception{
        for(String path:new String[]{"/api/applications/fake/resume-association","/api/applications/fake/resume-association/file","/api/applications/fake/requirements"}){
            assertEquals(403,apply("GET",path,HOST,ORIGIN));assertEquals(403,apply("PUT",path,HOST,ORIGIN));
        }
        assertEquals(200,apply("GET","/api/applications/me",HOST,ORIGIN));
        class InspectableRegistry extends org.springframework.web.servlet.config.annotation.InterceptorRegistry {
            java.util.List<Object> entries(){return getInterceptors();}
        }
        var registry=new InspectableRegistry();new HostedPilotMethodGate().addInterceptors(registry);
        var mapped=(org.springframework.web.servlet.handler.MappedInterceptor)registry.entries().get(0);
        var controller=new com.careeros.careeros_backend.controller.ApplicationResumeAssociationController(null);
        var method=new org.springframework.web.method.HandlerMethod(controller,controller.getClass().getMethod("getOwn",String.class));
        var exception=assertThrows(org.springframework.web.server.ResponseStatusException.class,()->mapped.getInterceptor().preHandle(new MockHttpServletRequest("GET","/api/applications/fake/resume-association"),new MockHttpServletResponse(),method));
        assertEquals(403,exception.getStatusCode().value());
    }
    @Test void practiceBankIsAllowedButPrivateSessionStorageIsClosedByBothGates()throws Exception{
        assertEquals(200,apply("GET","/api/interview-practice/bank",HOST,ORIGIN));
        assertEquals(403,apply("GET","/api/interview-practice/sessions",HOST,ORIGIN));
        assertEquals(403,apply("PUT","/api/interview-practice/sessions/fictional",HOST,ORIGIN));
        class InspectableRegistry extends org.springframework.web.servlet.config.annotation.InterceptorRegistry {java.util.List<Object> entries(){return getInterceptors();}}
        var registry=new InspectableRegistry();new HostedPilotMethodGate().addInterceptors(registry);
        var mapped=(org.springframework.web.servlet.handler.MappedInterceptor)registry.entries().get(0);
        var controller=new com.careeros.careeros_backend.controller.InterviewPracticeController(null);
        var list=new org.springframework.web.method.HandlerMethod(controller,controller.getClass().getMethod("list"));
        var bank=new org.springframework.web.method.HandlerMethod(controller,controller.getClass().getMethod("bank"));
        var req=new MockHttpServletRequest("GET","/api/interview-practice/sessions");
        var exception=assertThrows(org.springframework.web.server.ResponseStatusException.class,()->mapped.getInterceptor().preHandle(req,new MockHttpServletResponse(),list));
        assertEquals(403,exception.getStatusCode().value());
        assertTrue(mapped.getInterceptor().preHandle(new MockHttpServletRequest("GET","/api/interview-practice/bank"),new MockHttpServletResponse(),bank));
    }
    @Test void externalAiOnlyDisabledStatusIsAvailableInHostedPilot()throws Exception{
        assertEquals(200,apply("GET","/api/ai/copilot/status",HOST,ORIGIN));
        for(String path:new String[]{"/api/ai/copilot/preview","/api/ai/copilot/generate","/api/ai/copilot/results","/api/ai/copilot/results/fixture","/api/ai/copilot/threads","/api/ai/copilot/threads/fixture","/api/copilot/plans","/api/copilot/plans/fixture","/api/career-progress/current","/api/career-progress/snapshots","/api/career-progress/snapshots/fixture","/api/career-explorer/saved","/api/professional-records/me","/api/notifications/me","/api/help-feedback/me","/api/help-feedback/me/fixture"})
            assertEquals(403,apply("POST",path,HOST,ORIGIN));
        class InspectableRegistry extends org.springframework.web.servlet.config.annotation.InterceptorRegistry {java.util.List<Object> entries(){return getInterceptors();}}
        var registry=new InspectableRegistry();new HostedPilotMethodGate().addInterceptors(registry);
        var mapped=(org.springframework.web.servlet.handler.MappedInterceptor)registry.entries().get(0);
        var controller=new com.careeros.careeros_backend.controller.CentralAiController(null,null);
        var method=new org.springframework.web.method.HandlerMethod(controller,controller.getClass().getMethod("results"));
        var help=new com.careeros.careeros_backend.controller.HelpFeedbackController(null);
        var helpMethod=new org.springframework.web.method.HandlerMethod(help,help.getClass().getMethod("getOwn"));
        assertEquals(403,assertThrows(org.springframework.web.server.ResponseStatusException.class,()->mapped.getInterceptor().preHandle(new MockHttpServletRequest("GET","/api/help-feedback/me"),new MockHttpServletResponse(),helpMethod)).getStatusCode().value());
        var notification=new com.careeros.careeros_backend.controller.NotificationController(null);
        var notificationMethod=new org.springframework.web.method.HandlerMethod(notification,notification.getClass().getMethod("getOwn"));
        assertEquals(403,assertThrows(org.springframework.web.server.ResponseStatusException.class,()->mapped.getInterceptor().preHandle(new MockHttpServletRequest("GET","/api/notifications/me"),new MockHttpServletResponse(),notificationMethod)).getStatusCode().value());
        var professional=new com.careeros.careeros_backend.controller.ProfessionalRecordsController(null);
        var professionalMethod=new org.springframework.web.method.HandlerMethod(professional,professional.getClass().getMethod("getOwn"));
        assertEquals(403,assertThrows(org.springframework.web.server.ResponseStatusException.class,()->mapped.getInterceptor().preHandle(new MockHttpServletRequest("GET","/api/professional-records/me"),new MockHttpServletResponse(),professionalMethod)).getStatusCode().value());
        var explorer=new com.careeros.careeros_backend.controller.CareerExplorerSavedController(null);
        var explorerMethod=new org.springframework.web.method.HandlerMethod(explorer,explorer.getClass().getMethod("getOwn"));
        assertEquals(403,assertThrows(org.springframework.web.server.ResponseStatusException.class,()->mapped.getInterceptor().preHandle(new MockHttpServletRequest("GET","/api/career-explorer/saved"),new MockHttpServletResponse(),explorerMethod)).getStatusCode().value());
        var progress=new com.careeros.careeros_backend.controller.LocalProgressObservationController(null);
        var progressMethod=new org.springframework.web.method.HandlerMethod(progress,progress.getClass().getMethod("listOwn"));
        assertEquals(403,assertThrows(org.springframework.web.server.ResponseStatusException.class,()->mapped.getInterceptor().preHandle(new MockHttpServletRequest("GET","/api/career-progress/snapshots"),new MockHttpServletResponse(),progressMethod)).getStatusCode().value());
        var guided=new com.careeros.careeros_backend.controller.GuidedPlanController(null);
        var planMethod=new org.springframework.web.method.HandlerMethod(guided,guided.getClass().getMethod("listOwn"));
        assertEquals(403,assertThrows(org.springframework.web.server.ResponseStatusException.class,()->mapped.getInterceptor().preHandle(new MockHttpServletRequest("GET","/api/copilot/plans"),new MockHttpServletResponse(),planMethod)).getStatusCode().value());
        var threadMethod=new org.springframework.web.method.HandlerMethod(controller,controller.getClass().getMethod("listThreads"));
        assertEquals(403,assertThrows(org.springframework.web.server.ResponseStatusException.class,()->mapped.getInterceptor().preHandle(new MockHttpServletRequest("GET","/api/ai/copilot/threads"),new MockHttpServletResponse(),threadMethod)).getStatusCode().value());
        assertEquals(403,assertThrows(org.springframework.web.server.ResponseStatusException.class,()->mapped.getInterceptor().preHandle(new MockHttpServletRequest("GET","/api/ai/copilot/results"),new MockHttpServletResponse(),method)).getStatusCode().value());
    }
    @Test void hostOriginAndClosedEndpoints()throws Exception {
        assertEquals(421,apply("GET","/dashboard","wrong.example.test",null));
        assertEquals(403,apply("GET","/api/auth/csrf",HOST,"https://wrong.example.test"));
        assertEquals(403,apply("POST","/api/auth/login",HOST,null));
        assertEquals(200,apply("POST","/api/auth/login",HOST,ORIGIN));
        for(String path:new String[]{"/api/auth/signup","/api/auth/password/reset/request","/api/auth/password/reset/confirm","/api/auth/verification/confirm","/api/jobs/search","/api/project-evidence/analyze","/api/privacy/erase","/api/resumes/upload","/api/resume-analysis/preview","/api/resume-analysis/preview/editable","/api/resume-analysis/preview/editable-saved"})
            assertEquals(403,apply("POST",path,HOST,ORIGIN));
        assertEquals(200,apply("GET","/healthz",null,null));
    }
}

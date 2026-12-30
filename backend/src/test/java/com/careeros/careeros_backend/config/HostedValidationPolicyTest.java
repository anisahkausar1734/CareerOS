package com.careeros.careeros_backend.config;

import com.careeros.careeros_backend.dto.*;
import com.careeros.careeros_backend.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class HostedValidationPolicyTest {
    static final String ACCESS="a10b29cd".repeat(8);
    static final String ORIGIN="https://validation-fixture.onrender.com",HOST="validation-fixture.onrender.com";
    static final Instant FIXED=Instant.parse("2026-12-30T09:10:00Z");
    static String digest(){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(ACCESS.getBytes(StandardCharsets.US_ASCII)));}catch(Exception e){throw new AssertionError(e);}}
    static MockEnvironment env(String provider,Instant expires){
        boolean mail="mail".equals(provider);
        var env=new MockEnvironment();
        env.setActiveProfiles("hosted-pilot",mail?"hosted-mail-validation":"hosted-integration-validation");
        Map.ofEntries(
            Map.entry("careeros.hosted-validation.mode",mail?"mail":"integration"),
            Map.entry("careeros.hosted-validation.provider",provider),
            Map.entry("careeros.hosted-validation.operator-ack","true"),
            Map.entry("careeros.hosted-validation.exclusive-runtime-ack","true"),
            Map.entry("careeros.hosted-validation.ledger-handover-ack","true"),
            Map.entry("careeros.hosted-validation.access-sha256",digest()),
            Map.entry("careeros.hosted-validation.expires-at",expires.toString()),
            Map.entry("careeros.hosted-pilot.enabled","true"),
            Map.entry("careeros.hosted-pilot.synthetic-ack","true"),
            Map.entry("careeros.hosted-pilot.origin",ORIGIN),
            Map.entry("RENDER_EXTERNAL_URL",ORIGIN),
            Map.entry("careeros.hosted-pilot.emails",mail?"mailbox@fixture-college.edu":"pilot@example.test"),
            Map.entry("careeros.release.mode",mail?"hosted-mail-validation":"hosted-integration-validation"),
            Map.entry("careeros.ops.admission-enabled","true"),
            Map.entry("server.address","0.0.0.0"),
            Map.entry("server.forward-headers-strategy","none"),
            Map.entry("server.servlet.session.cookie.secure","true"),
            Map.entry("server.servlet.session.cookie.http-only","true"),
            Map.entry("server.servlet.session.cookie.same-site","lax"),
            Map.entry("spring.mongodb.uri","mongodb+srv://fixture:synthetic@cluster.example.mongodb.net/"+(mail?"careeros_mail_validation_hosted_test":"careeros_hosted_synthetic_v_fixture")+"?tls=true&timeoutms=5000")
        ).forEach(env::setProperty);
        if(mail)Map.of("careeros.mail-validation.enabled","true","careeros.mail-validation.controlled-recipient-ack","true","careeros.mail-validation.verified-sender-ack","true",
            "careeros.mail-validation.free-plan-ack","true","careeros.mail-validation.privacy-settings-ack","true","careeros.mail-validation.sender","sender@fixture-college.edu","careeros.mail-validation.recipients","mailbox@fixture-college.edu","careeros.mail-validation.api-key","fixture-only-no-network").forEach(env::setProperty);
        return env;
    }
    static HostedValidationPolicy p(String provider){return HostedValidationPolicy.from(env(provider,FIXED.plusSeconds(600)),Clock.fixed(FIXED,ZoneOffset.UTC));}
    @Test void modesRequireExplicitIndependentAttestationsAndExactAccount(){
        assertFalse(HostedValidationPolicy.from(new MockEnvironment()).enabled());
        for(String provider:List.of("jsearch","github","groq","mail")){
            var v=p(provider);assertTrue(v.active());assertEquals(provider,v.provider());assertTrue(v.accepts(ACCESS));assertFalse(v.accepts("f".repeat(64)));
            assertFalse(v.toString().contains(digest()));assertFalse(v.accepts(ACCESS+" "));
        }
        for(var kv:Map.of("careeros.hosted-validation.operator-ack","false","careeros.hosted-validation.exclusive-runtime-ack","false","careeros.hosted-validation.ledger-handover-ack","false",
            "careeros.hosted-pilot.emails","pilot@example.test,other@example.test","careeros.hosted-validation.access-sha256","x","careeros.ai.enabled","true").entrySet())
            assertThrows(IllegalStateException.class,()->HostedValidationPolicy.from(env("github",FIXED.plusSeconds(600)).withProperty(kv.getKey(),kv.getValue()),Clock.fixed(FIXED,ZoneOffset.UTC)),kv.getKey());
        assertThrows(IllegalStateException.class,()->HostedValidationPolicy.from(env("mail",FIXED.plusSeconds(600)).withProperty("careeros.hosted-pilot.emails","other@fixture-college.edu"),Clock.fixed(FIXED,ZoneOffset.UTC)));
        var wrong=env("github",FIXED.plusSeconds(600));wrong.addActiveProfile("mail-validation");
        assertThrows(IllegalStateException.class,()->HostedValidationPolicy.from(wrong,Clock.fixed(FIXED,ZoneOffset.UTC)));
    }
    @Test void expiryCannotCrossQuotaHourNorBeRenewedFromAnExpiredWindow(){
        for(Instant expiry:List.of(FIXED,FIXED.minusSeconds(1),FIXED.plusSeconds(3600)))
            assertThrows(IllegalStateException.class,()->HostedValidationPolicy.from(env("github",expiry),Clock.fixed(FIXED,ZoneOffset.UTC)));
        var time=new java.util.concurrent.atomic.AtomicReference<>(FIXED);
        Clock clock=new Clock(){public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId z){return this;}public Instant instant(){return time.get();}};
        var v=HostedValidationPolicy.from(env("github",FIXED.plusSeconds(10)),clock);assertTrue(v.accepts(ACCESS));
        time.set(FIXED.plusSeconds(10));assertFalse(v.active());assertFalse(v.accepts(ACCESS));
        assertFalse(HostedValidationGate.allowMethod(v,"PublicRepositoryEvidenceController","analyzePublic"));
    }
    private static String uri(String database){return "mongodb+srv://fixture:synthetic@cluster.example.mongodb.net/"+database+"?tls=true&timeoutms=5000";}
    @Test void dedicatedHostedNamesFitAtlas38ByteLimitWithoutBroadeningModes(){
        Instant expiry=Instant.now().truncatedTo(ChronoUnit.HOURS).plusSeconds(3600);
        String integration="careeros_hosted_synthetic_v_",mail="careeros_mail_validation_hosted_";
        for(String db:List.of(integration+"abc",integration+"smoke",integration+"1234567890",mail+"abc",mail+"smoke",mail+"123456")){
            assertTrue(db.getBytes(StandardCharsets.UTF_8).length<=38);
            var policy=HostedPilotPolicy.from(env(db.startsWith(mail)?"mail":"github",expiry).withProperty("spring.mongodb.uri",uri(db)));
            assertTrue(policy.validation().enabled());
        }
        assertEquals(38,(integration+"1234567890").getBytes(StandardCharsets.UTF_8).length);
        assertEquals(38,(mail+"123456").getBytes(StandardCharsets.UTF_8).length);
        for(String db:List.of(integration+"ab",integration+"12345678901",integration+"ABC",integration+"éab",integration+"%61bc","careeros_hosted_synthetic_validation_smoke","careeros_hosted_synthetic_other","careeros_staging",mail+"smoke"))
            assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(env("github",expiry).withProperty("spring.mongodb.uri",uri(db))),db);
        for(String db:List.of(mail+"ab",mail+"1234567",mail+"ABC",mail+"éab",mail+"%61bc","careeros_mail_validation_other","careeros_staging",integration+"smoke"))
            assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(env("mail",expiry).withProperty("spring.mongodb.uri",uri(db))),db);
        // The ordinary closed synthetic pilot still permits the new isolated
        // name for initial bootstrap, but has no temporary capability mode.
        var pilot=env("github",expiry).withProperty("careeros.hosted-validation.mode","")
            .withProperty("careeros.release.mode","hosted-synthetic").withProperty("spring.mongodb.uri",uri(integration+"smoke"));
        pilot.setActiveProfiles("hosted-pilot");
        var ordinary=HostedPilotPolicy.from(pilot);
        assertTrue(ordinary.enabled());assertFalse(ordinary.validation().enabled());
    }
    @Test void configuredStartupRequiresExactHttpsRenderOriginAndFreshDedicatedDatabase(){
        Instant expiry=Instant.now().truncatedTo(ChronoUnit.HOURS).plusSeconds(3600);
        assertTrue(HostedPilotPolicy.from(env("github",expiry)).validation().integration());
        assertTrue(HostedPilotPolicy.from(env("mail",expiry)).validation().mail());
        for(String provider:List.of("github","mail")){
            assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(env(provider,expiry).withProperty("careeros.hosted-pilot.origin","https://wrong.onrender.com")));
            assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(env(provider,expiry).withProperty("spring.mongodb.uri","mongodb+srv://fixture:synthetic@cluster.example.mongodb.net/careeros_staging?tls=true&timeoutms=5000")));
            assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(env(provider,expiry).withProperty("server.servlet.session.cookie.secure","false")));
        }
    }
    private static int request(HostedValidationPolicy v,String verb,String path,String host,String origin,String token,boolean extraHeader)throws Exception{
        MockHttpServletRequest req=new MockHttpServletRequest(verb,path);req.addHeader("Host",host);if(origin!=null)req.addHeader("Origin",origin);
        if(token!=null)req.addHeader(HostedValidationPolicy.HEADER,token);if(extraHeader)req.addHeader(HostedValidationPolicy.HEADER,token);
        if("POST".equals(verb)){req.setContentType("application/json");req.setContent("{}".getBytes(StandardCharsets.US_ASCII));}
        MockHttpServletResponse res=new MockHttpServletResponse();
        new HostedPilotRequestFilter(new HostedPilotPolicy(true,ORIGIN,HOST,v)).doFilter(req,res,(r,s)->((MockHttpServletResponse)s).setStatus(204));
        return res.getStatus();
    }
    @Test void rawRequestsRequireHostOriginOperatorCredentialAndExactSelectedRoute()throws Exception{
        var v=p("github");
        assertEquals(204,request(v,"GET","/hosted-validation",HOST,null,null,false));
        assertEquals(403,request(v,"GET","/api/auth/csrf",HOST,null,null,false));
        assertEquals(403,request(v,"POST","/api/project-evidence/analyze",HOST,ORIGIN,"f".repeat(64),false));
        assertEquals(403,request(v,"POST","/api/project-evidence/analyze",HOST,ORIGIN,ACCESS,true));
        assertEquals(421,request(v,"POST","/api/project-evidence/analyze","wrong.onrender.com",ORIGIN,ACCESS,false));
        assertEquals(403,request(v,"POST","/api/project-evidence/analyze",HOST,null,ACCESS,false));
        assertEquals(403,request(v,"POST","/api/project-evidence/analyze",HOST,"https://wrong.onrender.com",ACCESS,false));
        assertEquals(204,request(v,"POST","/api/project-evidence/analyze",HOST,ORIGIN,ACCESS,false));
        for(String path:List.of("/api/jobs/search","/api/ai/copilot/generate","/api/auth/signup","/api/auth/password/reset/request","/api/project-evidence/analyze/","/api/%70roject-evidence/analyze","/api/resumes/upload"))
            assertEquals(403,request(v,"POST",path,HOST,ORIGIN,ACCESS,false),path);
        assertEquals(204,request(p("mail"),"POST","/api/auth/signup",HOST,ORIGIN,ACCESS,false));
        assertEquals(403,request(p("mail"),"POST","/api/project-evidence/analyze",HOST,ORIGIN,ACCESS,false));
        assertEquals(403,request(p("mail"),"GET","/api/student-profile/me",HOST,null,ACCESS,false));
    }
    @Test void handlerIdentityIndependentlyRestrictsMethods(){
        assertTrue(HostedValidationGate.allowMethod(p("jsearch"),"JobRecommendationController","searchJobs"));
        assertTrue(HostedValidationGate.allowMethod(p("jsearch"),"InternshipController","search"));
        assertFalse(HostedValidationGate.allowMethod(p("jsearch"),"InternshipController","getRecommendations"));
        assertFalse(HostedValidationGate.allowMethod(p("groq"),"CentralAiController","createThread"));
        assertTrue(HostedValidationGate.allowMethod(p("groq"),"CentralAiController","preview"));
        assertFalse(HostedValidationGate.allowMethod(p("groq"),"AuthController","signup"));
        assertFalse(HostedValidationGate.allowMethod(p("mail"),"CentralAiController","status"));
        assertFalse(HostedValidationGate.allowMethod(p("mail"),"StudentProfileController","saveProfile"));
    }
    @Test void actualBodyLimitAppliesEvenWhenLengthIsNotDeclared()throws Exception{
        var gate=new HostedValidationBodyGate(env("github",Instant.now().truncatedTo(ChronoUnit.HOURS).plusSeconds(3600)));
        var good=new org.springframework.mock.http.MockHttpInputMessage("{}".getBytes(StandardCharsets.US_ASCII));
        assertArrayEquals("{}".getBytes(StandardCharsets.US_ASCII),gate.beforeBodyRead(good,null,null,null).getBody().readAllBytes());
        var large=new org.springframework.mock.http.MockHttpInputMessage(new byte[8193]);
        assertEquals(400,assertThrows(ResponseStatusException.class,()->gate.beforeBodyRead(large,null,null,null)).getStatusCode().value());
    }
    @Test void typedBodyFixturesRejectArbitraryProviderContextAndWrongInbox(){
        JobSearchRequest search=new JobSearchRequest();search.setRole("Software Engineer");search.setCity("India");
        assertDoesNotThrow(()->HostedValidationBodyGate.validate(p("jsearch"),search));
        search.setDreamCompany("Private name");assertThrows(ResponseStatusException.class,()->HostedValidationBodyGate.validate(p("jsearch"),search));
        var repo=new PublicRepositoryEvidenceService.Request(HostedValidationPolicy.REPOSITORY,false,null,true,true);
        assertDoesNotThrow(()->HostedValidationBodyGate.validate(p("github"),repo));
        assertThrows(ResponseStatusException.class,()->HostedValidationBodyGate.validate(p("github"),new PublicRepositoryEvidenceService.Request("https://github.com/other/repo",false,null,true,true)));
        var q=new AiCopilotProtocol.PreviewRequest(UUID.randomUUID().toString(),HostedValidationPolicy.QUESTION,"ENGLISH",false,false);
        assertDoesNotThrow(()->HostedValidationBodyGate.validate(p("groq"),q));
        assertThrows(ResponseStatusException.class,()->HostedValidationBodyGate.validate(p("groq"),new AiCopilotProtocol.PreviewRequest(q.operationId(),q.question(),"ENGLISH",true,false)));
        var mail=SignupRequest.builder().email("mailbox@fixture-college.edu").fullName("Mail validation").password("SyntheticPass123!").build();
        assertDoesNotThrow(()->HostedValidationBodyGate.validate(p("mail"),mail));
        mail.setEmail("other@fixture-college.edu");assertThrows(ResponseStatusException.class,()->HostedValidationBodyGate.validate(p("mail"),mail));
        assertThrows(ResponseStatusException.class,()->HostedValidationBodyGate.validate(p("github"),mail));
    }
}

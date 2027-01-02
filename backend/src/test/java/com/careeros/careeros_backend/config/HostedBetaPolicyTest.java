package com.careeros.careeros_backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.*;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

public class HostedBetaPolicyTest {
    public static final String HOST="beta-fixture.onrender.com",ORIGIN="https://"+HOST,EMAIL="student@fixture-college.edu";
    public static final String TOKEN="a10b29cd".repeat(8);
    static final Instant NOW=Instant.parse("2026-12-30T09:00:00Z");
    public static String digest(String token){try{return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)));}catch(Exception e){throw new AssertionError(e);}}
    public static MockEnvironment valid(Instant now){
        var env=new MockEnvironment();
        env.setActiveProfiles("hosted-pilot","hosted-invite-beta");
        for(String flag:List.of("operator-ack","adults-only-ack","privacy-ops-ack","backup-drill-ack","mail.free-plan-ack","mail.verified-sender-ack","mail.privacy-settings-ack","mail.exclusive-runtime-ack","mail.ledger-handover-ack"))env.setProperty("careeros.beta."+flag,"true");
        Map.ofEntries(Map.entry("careeros.beta.enabled","true"),Map.entry("careeros.beta.invites",EMAIL+"="+digest(TOKEN)),
            Map.entry("careeros.beta.contact","operator@fixture-college.edu"),Map.entry("careeros.beta.mail.sender","sender@fixture-college.edu"),
            Map.entry("careeros.beta.mail.api-key","fixture-no-network"),Map.entry("careeros.beta.starts-at",now.minusSeconds(60).toString()),
            Map.entry("careeros.beta.expires-at",now.plusSeconds(600).toString()),Map.entry("careeros.hosted-pilot.enabled","true"),
            Map.entry("careeros.release.mode","hosted-invite-beta"),Map.entry("careeros.hosted-pilot.origin",ORIGIN),Map.entry("RENDER_EXTERNAL_URL",ORIGIN),
            Map.entry("careeros.ops.admission-enabled","true"),Map.entry("careeros.ops.preflight-on-start","true"),
            Map.entry("server.address","0.0.0.0"),Map.entry("server.forward-headers-strategy","none"),
            Map.entry("server.servlet.session.cookie.secure","true"),Map.entry("server.servlet.session.cookie.http-only","true"),Map.entry("server.servlet.session.cookie.same-site","lax"),
            Map.entry("spring.mongodb.uri","mongodb+srv://fixture:synthetic@cluster.example.mongodb.net/careeros_hosted_beta_smoke?tls=true&w=majority&timeoutms=5000&serverselectiontimeoutms=5000&connecttimeoutms=5000&sockettimeoutms=5000")
        ).forEach(env::setProperty);
        return env;
    }
    public static HostedBetaPolicy fixture(Instant start,Clock clock){return HostedBetaPolicy.from(valid(start),clock);}
    @Test void explicitModeConsentAndExactInviteConfiguration(){
        assertFalse(HostedBetaPolicy.from(new MockEnvironment()).enabled());
        var env=valid(NOW);var beta=HostedBetaPolicy.from(env,Clock.fixed(NOW,ZoneOffset.UTC));
        assertTrue(beta.active());assertTrue(beta.acceptsInvite(EMAIL,TOKEN));assertFalse(beta.acceptsInvite("other@fixture-college.edu",TOKEN));assertFalse(beta.acceptsInvite(EMAIL,"f".repeat(64)));assertFalse(beta.toString().contains(TOKEN));
        for(var bad:Map.of("careeros.beta.operator-ack","false","careeros.beta.mail.ledger-handover-ack","false","careeros.beta.backup-drill-ack","false","careeros.beta.adults-only-ack","false","careeros.ai.enabled","true","careeros.hosted-pilot.synthetic-ack","true","careeros.hosted-pilot.emails","pilot@example.test","careeros.hosted-validation.mode","integration").entrySet())
            assertThrows(IllegalStateException.class,()->HostedBetaPolicy.from(valid(NOW).withProperty(bad.getKey(),bad.getValue()),Clock.fixed(NOW,ZoneOffset.UTC)),bad.getKey());
        assertThrows(IllegalStateException.class,()->HostedBetaPolicy.from(valid(NOW).withProperty("careeros.beta.invites","pilot@example.test="+digest(TOKEN)),Clock.fixed(NOW,ZoneOffset.UTC)));
        assertThrows(IllegalStateException.class,()->HostedBetaPolicy.from(valid(NOW).withProperty("careeros.beta.invites",EMAIL+"="+digest(TOKEN)+",other@fixture-college.edu="+digest(TOKEN)),Clock.fixed(NOW,ZoneOffset.UTC)));
        String six=java.util.stream.IntStream.range(0,6).mapToObj(n->"student"+n+"@fixture-college.edu="+digest(TOKEN+n)).collect(java.util.stream.Collectors.joining(","));
        assertThrows(IllegalStateException.class,()->HostedBetaPolicy.from(valid(NOW).withProperty("careeros.beta.invites",six),Clock.fixed(NOW,ZoneOffset.UTC)));
    }
    @Test void actualHostedOriginCookieAndDedicatedDatabaseGuardRemain(){
        Instant now=Instant.now();var policy=HostedPilotPolicy.from(valid(now));assertTrue(policy.enabled());assertTrue(policy.beta().enabled());assertFalse(policy.validation().enabled());
        String max="careeros_hosted_beta_"+"x".repeat(17);assertEquals(38,max.getBytes(StandardCharsets.US_ASCII).length);
        assertTrue(HostedPilotPolicy.from(valid(now).withProperty("spring.mongodb.uri","mongodb+srv://fixture:synthetic@cluster.example.mongodb.net/"+max+"?tls=true&w=majority&timeoutms=5000&serverselectiontimeoutms=5000&connecttimeoutms=5000&sockettimeoutms=5000")).beta().enabled());
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid(now).withProperty("spring.mongodb.uri","mongodb+srv://fixture:synthetic@cluster.example.mongodb.net/careeros_hosted_beta_smoke?tls=true&w=0&timeoutms=5000")));
        for(String db:List.of("careeros_staging","careeros_hosted_synthetic_v_smoke","careeros_mail_validation_hosted_smoke","careeros_hosted_beta_"+"x".repeat(18)))
            assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid(now).withProperty("spring.mongodb.uri","mongodb+srv://fixture:synthetic@cluster.example.mongodb.net/"+db+"?tls=true&timeoutms=5000")));
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid(now).withProperty("careeros.hosted-pilot.origin","https://wrong.onrender.com")));
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid(now).withProperty("server.servlet.session.cookie.secure","false")));
        assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid(now).withProperty("careeros.privacy.single-instance-erase","true")));
    }
    @Test void fixedExpiryDeniesAfterDeadlineAndNoLongerThan72h(){
        var time=new java.util.concurrent.atomic.AtomicReference<>(NOW);
        Clock clock=new Clock(){public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId z){return this;}public Instant instant(){return time.get();}};
        var b=HostedBetaPolicy.from(valid(NOW),clock);assertTrue(b.active());time.set(b.expiresAt());assertFalse(b.active());assertFalse(b.acceptsInvite(EMAIL,TOKEN));
        assertFalse(HostedBetaGate.allowMethod(b,"SkillGapController","getOwnSkillGap"));
        assertThrows(IllegalStateException.class,()->HostedBetaPolicy.from(valid(NOW).withProperty("careeros.beta.expires-at",NOW.plus(Duration.ofHours(73)).toString()),Clock.fixed(NOW,ZoneOffset.UTC)));
    }
    private static int call(HostedBetaPolicy b,String method,String path,String host,String origin)throws Exception{
        var r=new MockHttpServletRequest(method,path);r.addHeader("Host",host);if(origin!=null)r.addHeader("Origin",origin);
        if("POST".equals(method)){r.setContentType("application/json");r.setContent("{}".getBytes(StandardCharsets.US_ASCII));}
        var response=new MockHttpServletResponse();
        new HostedPilotRequestFilter(new HostedPilotPolicy(true,ORIGIN,HOST,HostedValidationPolicy.disabled(),b)).doFilter(r,response,(req,res)->((MockHttpServletResponse)res).setStatus(204));
        return response.getStatus();
    }
    @Test void rawAndResolvedGatesAllowOnlyExactBetaSurface()throws Exception{
        var b=HostedBetaPolicy.from(valid(NOW),Clock.fixed(NOW,ZoneOffset.UTC));
        assertEquals(302,call(b,"GET","/",HOST,null));
        assertEquals(204,call(b,"GET","/beta",HOST,null));
        assertEquals(204,call(b,"POST","/api/beta/signup",HOST,ORIGIN));
        assertEquals(421,call(b,"GET","/api/beta/status","wrong.onrender.com",null));
        assertEquals(403,call(b,"POST","/api/beta/signup",HOST,null));
        assertEquals(403,call(b,"POST","/api/beta/signup",HOST,"https://wrong.onrender.com"));
        for(String path:List.of("/api/auth/signup","/api/resumes/upload","/api/jobs/search","/api/project-evidence/analyze","/api/ai/copilot/generate","/api/privacy/erase","/api/beta/signup/","/api/%62eta/signup","/api/career/skill-gap/me"))
            assertEquals(403,call(b,"POST",path,HOST,ORIGIN),path);
        assertEquals(403,call(b,"GET","/api/student-profile/student@fixture-college.edu",HOST,null));
        assertTrue(HostedBetaGate.allowMethod(b,"HostedBetaProfileController","getOwn"));assertTrue(HostedBetaGate.allowMethod(b,"PrivacyController","exportOwn"));
        assertFalse(HostedBetaGate.allowMethod(b,"PrivacyController","eraseOwn"));assertFalse(HostedBetaGate.allowMethod(b,"AuthController","signup"));
        assertFalse(HostedBetaGate.allowMethod(b,"CentralAiController","status"));assertFalse(HostedBetaGate.allowMethod(b,"SkillGapController","saveOwnSkillGap"));
    }
    @Test void allCuratedRoadmapRowsFitTheBetaExportLimit(){
        int total=com.careeros.careeros_backend.skillgap.RoleSkillRubric.supportedRoles().stream()
            .map(com.careeros.careeros_backend.skillgap.RoleSkillRubric::resolve).map(Optional::orElseThrow)
            .mapToInt(r->r.foundation().size()+r.later().size()+2).sum();
        assertTrue(total<=250,"All possible role milestones must fit one owner export");
    }
    @Test void passwordlessSignupRequiresConsentInviteAndRejectsUnexpectedFields() {
        var j=JsonMapper.builder().build();
        String request="{\"email\":\"student@fixture-college.edu\",\"fullName\":\"Fictional student\",\"adult\":true,\"privacyVersion\":\"beta-v1\",\"inviteToken\":\"fixture\"}";
        assertDoesNotThrow(()->HostedBetaBodyGate.validate("HostedBetaController","signup",j.readTree(request)));
        assertDoesNotThrow(()->HostedBetaBodyGate.validate("HostedBetaController","signup",j.readTree(request.substring(0,request.length()-1)+",\"password\":\"legacy-ignored\"}")));
        for(String bad:List.of(request.replace(",\"adult\":true",""),request.substring(0,request.length()-1)+",\"role\":\"ADMIN\"}",request.substring(0,request.length()-1)+",\"password\":123}"))
            assertThrows(ResponseStatusException.class,()->HostedBetaBodyGate.validate("HostedBetaController","signup",j.readTree(bad)));
    }
    @Test void onlyMinimalProfileAndFixedLocalGuidanceBodiesAllowed(){
        var j=JsonMapper.builder().build();
        assertDoesNotThrow(()->HostedBetaBodyGate.validate("HostedBetaProfileController","saveOwn",j.readTree("{\"fullName\":\"Beta student\",\"skills\":[\"Python\"],\"weeklyHours\":0}")));
        for(String bad:List.of("{\"fullName\":\"Student\",\"phoneNumber\":null}","{\"fullName\":\"Student\",\"email\":\"other@fixture-college.edu\"}","{\"fullName\":\"Student\",\"collegeName\":\"Private\"}","{\"fullName\":\"Student\",\"skills\":[\"person@fixture-college.edu\"]}","{\"fullName\":\"Student\",\"weeklyHours\":\"5\"}"))
            assertThrows(ResponseStatusException.class,()->HostedBetaBodyGate.validate("HostedBetaProfileController","saveOwn",j.readTree(bad)));
        assertDoesNotThrow(()->HostedBetaBodyGate.validate("HostedBetaProfileController","saveOwn",j.readTree("{\"fullName\":\"Student\",\"nextGoal\":\"LEARN_SKILLS\",\"nextGoals\":[\"LEARN_SKILLS\",\"BUILD_PROJECTS\"]}")));
        assertThrows(ResponseStatusException.class,()->HostedBetaBodyGate.validate("HostedBetaProfileController","saveOwn",j.readTree("{\"fullName\":\"Student\",\"nextGoals\":[123]}")));
        assertDoesNotThrow(()->HostedBetaBodyGate.validate("LocalCareerCopilotController","askOwn",j.readTree("{\"question\":\"Which skills should I learn next?\"}")));
        assertThrows(ResponseStatusException.class,()->HostedBetaBodyGate.validate("LocalCareerCopilotController","askOwn",j.readTree("{\"question\":\"Review resume\"}")));
    }
}

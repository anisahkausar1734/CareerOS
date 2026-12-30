package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.StudentProfile;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class CentralAiProtocolTest {
    static final Instant NOW=Instant.parse("2026-12-27T12:00:00Z");
    static MockEnvironment enabled(Instant time){
        var env=new MockEnvironment();
        for(String key:List.of("enabled","free-account-verified","no-billing-verified","zdr-verified","terms-verified","dedicated-org-verified","window-safety-verified"))env.withProperty("careeros.ai."+key,"true");
        env.withProperty("careeros.ai.model",CentralAiPolicy.MODEL).withProperty("careeros.ai.key","synthetic-test-key")
            .withProperty("careeros.ai.verified-at",time.minusSeconds(120).toString())
            .withProperty("careeros.ai.daily-request-cap","4").withProperty("careeros.ai.monthly-request-cap","40")
            .withProperty("careeros.ai.user-daily-request-cap","2").withProperty("careeros.ai.daily-token-cap","40000").withProperty("careeros.ai.monthly-token-cap","400000")
            .withProperty("careeros.ai.verified-minute-request-cap","1").withProperty("careeros.ai.verified-minute-token-cap","8000").withProperty("careeros.ai.verified-minute-token-mode","split")
            .withProperty("careeros.ai.verified-minute-input-cap","6144").withProperty("careeros.ai.verified-minute-output-cap","1024");
        for(String key:List.of("baseline-daily-requests","baseline-monthly-requests","baseline-daily-tokens","baseline-monthly-tokens"))env.withProperty("careeros.ai."+key,"0");
        return env;
    }
    static CentralAiPolicy.Configuration config(){return new CentralAiPolicy(enabled(NOW),Clock.fixed(NOW,ZoneOffset.UTC)).current().orElseThrow();}
    @Test void hostedGroqOnlyWorksWithTheFullyValidatedIsolatedProfile(){
        Instant now=Instant.now(),expiry=now.truncatedTo(java.time.temporal.ChronoUnit.HOURS).plusSeconds(3600);
        var e=enabled(now);
        e.setActiveProfiles("hosted-pilot","hosted-integration-validation");
        java.util.Map.ofEntries(
            Map.entry("careeros.hosted-pilot.enabled","true"),Map.entry("careeros.hosted-pilot.synthetic-ack","true"),
            Map.entry("careeros.hosted-pilot.origin","https://fixture-validation.onrender.com"),Map.entry("RENDER_EXTERNAL_URL","https://fixture-validation.onrender.com"),
            Map.entry("careeros.hosted-pilot.emails","pilot@example.test"),Map.entry("careeros.release.mode","hosted-integration-validation"),
            Map.entry("careeros.hosted-validation.mode","integration"),Map.entry("careeros.hosted-validation.provider","groq"),
            Map.entry("careeros.hosted-validation.operator-ack","true"),Map.entry("careeros.hosted-validation.exclusive-runtime-ack","true"),
            Map.entry("careeros.hosted-validation.ledger-handover-ack","true"),Map.entry("careeros.hosted-validation.access-sha256","a10b29cd".repeat(8)),
            Map.entry("careeros.hosted-validation.expires-at",expiry.toString()),Map.entry("careeros.ops.admission-enabled","true"),
            Map.entry("server.address","0.0.0.0"),Map.entry("server.forward-headers-strategy","none"),
            Map.entry("server.servlet.session.cookie.secure","true"),Map.entry("server.servlet.session.cookie.http-only","true"),Map.entry("server.servlet.session.cookie.same-site","lax"),
            Map.entry("spring.mongodb.uri","mongodb+srv://fixture:synthetic@cluster.example.mongodb.net/careeros_hosted_synthetic_validation_fixture?tls=true&timeoutms=5000")
        ).forEach(e::setProperty);
        e.setProperty("careeros.ai.verified-at",now.toString());
        var policy=new CentralAiPolicy(e,Clock.fixed(now,ZoneOffset.UTC));
        assertTrue(policy.current().isPresent());assertTrue(policy.hostedValidationFor("pilot@example.test"));assertFalse(policy.hostedValidationFor("wrong@example.test"));
        e.setProperty("careeros.hosted-pilot.origin","https://unapproved.onrender.com");assertTrue(policy.current().isEmpty());
        e.setProperty("careeros.hosted-pilot.origin","https://fixture-validation.onrender.com");
        e.setProperty("careeros.ai.zdr-verified","false");assertTrue(policy.current().isEmpty());
        e.setProperty("careeros.ai.zdr-verified","true");
        e.setProperty("careeros.hosted-validation.provider","github");assertTrue(policy.current().isEmpty());
    }
    @Test void defaultOffAndCurrentOperatorAttestationsOnly(){
        assertTrue(new CentralAiPolicy(new MockEnvironment(),Clock.fixed(NOW,ZoneOffset.UTC)).current().isEmpty());
        var e=enabled(NOW);assertTrue(new CentralAiPolicy(e,Clock.fixed(NOW,ZoneOffset.UTC)).current().isPresent());
        for(String key:List.of("free-account-verified","no-billing-verified","zdr-verified","terms-verified","dedicated-org-verified","window-safety-verified"))
            assertTrue(new CentralAiPolicy(enabled(NOW).withProperty("careeros.ai."+key,"false"),Clock.fixed(NOW,ZoneOffset.UTC)).current().isEmpty());
        for(String key:List.of("careeros.hosted-pilot.enabled","careeros.production.enabled","careeros.session-validation.enabled","careeros.mail-validation.enabled","careeros.privacy.single-instance-erase"))
            assertTrue(new CentralAiPolicy(enabled(NOW).withProperty(key,"true"),Clock.fixed(NOW,ZoneOffset.UTC)).current().isEmpty());
        assertTrue(new CentralAiPolicy(enabled(NOW).withProperty("careeros.ai.verified-at",NOW.minus(Duration.ofDays(1)).toString()),Clock.fixed(NOW,ZoneOffset.UTC)).current().isEmpty());
        assertTrue(new CentralAiPolicy(enabled(NOW).withProperty("careeros.ai.verified-minute-input-cap","6143"),Clock.fixed(NOW,ZoneOffset.UTC)).current().isEmpty());
        assertTrue(new CentralAiPolicy(enabled(NOW).withProperty("careeros.ai.model","other-model"),Clock.fixed(NOW,ZoneOffset.UTC)).current().isEmpty());
        assertFalse(config().toString().contains("synthetic-test-key"));
    }
    @Test void exactPreviewNoPrivateRawContextAndCurrentFingerprint(){
        String id=UUID.randomUUID().toString();
        var input=AiCopilotProtocol.input(new AiCopilotProtocol.PreviewRequest(id,"Learn Java\r\nnext","ENGLISH",true,false));
        var profile=StudentProfile.builder().fullName("Fictional Name").email("fixture@example.test").currentYear("3rd Year").dreamRole("Backend Developer")
            .skills(List.of("Java","JS","Fictional secret skill")).nextGoal("FIND_INTERNSHIP").weeklyHours(4).build();
        var p=AiCopilotProtocol.prompt("owner",CentralAiPolicy.MODEL,input,profile);
        assertTrue(p.userPayload().contains("Backend Engineer"));assertTrue(p.userPayload().contains("javascript"));assertTrue(p.userPayload().contains("Third year"));
        assertFalse(p.userPayload().contains("Fictional"));assertFalse(p.userPayload().contains("fixture@example.test"));
        profile.setFullName("Different Name");assertEquals(p.fingerprint(),AiCopilotProtocol.prompt("owner",CentralAiPolicy.MODEL,input,profile).fingerprint());
        var equivalent=AiCopilotProtocol.input(new AiCopilotProtocol.PreviewRequest(id,"Learn Java\nnext","ENGLISH",true,false));
        assertEquals(p.fingerprint(),AiCopilotProtocol.prompt("owner",CentralAiPolicy.MODEL,equivalent,profile).fingerprint());
        byte[] secret=new byte[32];String token=AiCopilotProtocol.token(secret,p,NOW.plusSeconds(300));
        AiCopilotProtocol.verifyToken(secret,p,token,NOW);
        profile.setExploring(true);var changed=AiCopilotProtocol.prompt("owner",CentralAiPolicy.MODEL,input,profile);
        assertFalse(changed.userPayload().contains("recognizedTargetRole"));assertThrows(ResponseStatusException.class,()->AiCopilotProtocol.verifyToken(secret,changed,token,NOW));
        var other=AiCopilotProtocol.prompt("other",CentralAiPolicy.MODEL,input,profile);assertThrows(ResponseStatusException.class,()->AiCopilotProtocol.verifyToken(secret,other,token,NOW));
        assertThrows(ResponseStatusException.class,()->AiCopilotProtocol.verifyToken(secret,p,token,NOW.plusSeconds(301)));
    }
    @Test void inputAndOutputAreStrictAndDoNotPretendPiiRemoval(){
        String id=UUID.randomUUID().toString();
        for(String question:List.of("Email: me@example.test","Call 9876543210","https://example.test/private","<script>bad</script>"))
            assertThrows(ResponseStatusException.class,()->AiCopilotProtocol.input(new AiCopilotProtocol.PreviewRequest(id,question,"ENGLISH",false,false)));
        assertThrows(ResponseStatusException.class,()->AiCopilotProtocol.input(new AiCopilotProtocol.GenerateRequest(id,"Study Java","ENGLISH",false,false,"fake",false,true)));
        for(String output:List.of("{\"answer\":\"ok\",\"nextSteps\":[],\"uncertainties\":[],\"score\":100}","{\"answer\":\"<script>bad</script>\",\"nextSteps\":[],\"uncertainties\":[]}","{\"answer\":\"ok\",\"answer\":\"other\",\"nextSteps\":[],\"uncertainties\":[]}"))
            assertThrows(ResponseStatusException.class,()->AiCopilotProtocol.decodeAnswer(output));
        assertEquals("Practice fundamentals.",AiCopilotProtocol.decodeAnswer("{\"answer\":\"Practice fundamentals.\",\"nextSteps\":[],\"uncertainties\":[]}").answer());
        var mapper=new ObjectMapper();assertThrows(ResponseStatusException.class,()->AiCopilotProtocol.validateRequest(mapper.readTree("{\"operationId\":\"x\",\"question\":\"x\",\"language\":\"ENGLISH\",\"includeProfile\":false,\"regenerate\":false,\"rawResume\":\"private\"}"),false));
    }
    @Test void versionTwoBindsExactFeaturePriorAndReferenceWithoutSendingIds(){
        String op=UUID.randomUUID().toString(),prior=UUID.randomUUID().toString();
        var request=new AiCopilotProtocol.PreviewRequest(op,"Continue","ENGLISH",false,false,"TRACKER",true,"record1",2L,prior,5L,"My summary");
        var input=AiCopilotProtocol.input(request);
        Map<String,Object> one=new LinkedHashMap<>();one.put("status","AVAILABLE");one.put("count",2);
        Map<String,Object> two=new LinkedHashMap<>();two.put("count",2);two.put("status","AVAILABLE");
        Map<String,Object> priorContext=Map.of("historicalAiAnswerExcerpt","Try Java.","studentConfirmedSummary","My summary");
        var p=AiCopilotProtocol.prompt("owner",CentralAiPolicy.MODEL,input,null,one,priorContext);
        assertEquals(p.fingerprint(),AiCopilotProtocol.prompt("owner",CentralAiPolicy.MODEL,input,null,two,priorContext).fingerprint());
        assertFalse(p.userPayload().contains("record1"));assertFalse(p.userPayload().contains(prior));assertTrue(p.userPayload().contains("Try Java."));
        assertEquals("copilot-safe-v2",p.input().version());
        byte[] secret=new byte[32];String token=AiCopilotProtocol.token(secret,p,NOW.plusSeconds(300));
        var newInput=AiCopilotProtocol.input(new AiCopilotProtocol.PreviewRequest(op,"Continue","ENGLISH",false,false,"TRACKER",true,"record1",3L,prior,5L,"My summary"));
        var changed=AiCopilotProtocol.prompt("owner",CentralAiPolicy.MODEL,newInput,null,one,priorContext);
        assertThrows(ResponseStatusException.class,()->AiCopilotProtocol.verifyToken(secret,changed,token,NOW));
        assertThrows(ResponseStatusException.class,()->AiCopilotProtocol.input(new AiCopilotProtocol.PreviewRequest(op,"Ask","ENGLISH",false,false,"TRACKER",true,null,null,null,null,null)));
        assertThrows(ResponseStatusException.class,()->AiCopilotProtocol.input(new AiCopilotProtocol.PreviewRequest(op,"Ask","ENGLISH",false,false,"HOME",false,null,null,prior,1L,null)));
        var legacy=AiCopilotProtocol.prompt("owner",CentralAiPolicy.MODEL,AiCopilotProtocol.input(new AiCopilotProtocol.PreviewRequest(op,"Ask","ENGLISH",false,false)),null);
        String oldFingerprintBase="owner\n"+CentralAiPolicy.MODEL+"\n"+AiCopilotProtocol.VERSION+"\n"+legacy.systemInstruction()+"\n"+legacy.userPayload();
        assertNotEquals(AiCopilotProtocol.sha(oldFingerprintBase),legacy.fingerprint());
        assertEquals(AiCopilotProtocol.sha(oldFingerprintBase+"\nwire-v1:"+AiCopilotProtocol.sha(GroqAiProvider.requestBody(config(),legacy))),legacy.fingerprint());
    }
    @Test void exactIndexesRejectPartialSparseAndWrongKey(){
        var good=new Document("key",new Document("email",1).append("ownerAccountId",1).append("fingerprint",1)).append("unique",true);
        assertTrue(CentralAiIntegrity.uniqueFingerprint(good));assertFalse(CentralAiIntegrity.uniqueFingerprint(new Document(good).append("sparse",true)));
        assertFalse(CentralAiIntegrity.uniqueFingerprint(new Document(good).append("partialFilterExpression",new Document("hidden",false))));
        assertFalse(CentralAiIntegrity.uniqueFingerprint(new Document("key",new Document("fingerprint",1)).append("unique",true)));
        assertTrue(CentralAiIntegrity.ttlWindow(new Document("key",new Document("expiresAt",1)).append("expireAfterSeconds",0)));
    }
    @Test void freeCombinedAndSplitCapacityMustBeExplicitAndSufficient(){
        assertEquals(7168,CentralAiPolicy.MINUTE_RESERVE);assertTrue(CentralAiPolicy.MINUTE_RESERVE<=8000);
        var combined=enabled(NOW).withProperty("careeros.ai.verified-minute-token-mode","combined")
            .withProperty("careeros.ai.verified-minute-input-cap","").withProperty("careeros.ai.verified-minute-output-cap","");
        var clock=Clock.fixed(NOW,ZoneOffset.UTC);
        assertTrue(new CentralAiPolicy(combined,clock).current().isPresent());
        assertTrue(new CentralAiPolicy(combined.withProperty("careeros.ai.verified-minute-input-cap","6144"),clock).current().isEmpty());
        assertTrue(new CentralAiPolicy(enabled(NOW).withProperty("careeros.ai.verified-minute-token-mode",""),clock).current().isEmpty());
        assertTrue(new CentralAiPolicy(enabled(NOW).withProperty("careeros.ai.verified-minute-token-cap","7167"),clock).current().isEmpty());
        assertTrue(new CentralAiPolicy(enabled(NOW).withProperty("careeros.ai.verified-minute-output-cap","1023"),clock).current().isEmpty());
        assertTrue(new CentralAiPolicy(enabled(NOW).withProperty("careeros.ai.verified-minute-token-cap","7168"),clock).current().isPresent());
    }
    @Test void shortMixedLanguageV4ThreadAndSelectedContextFitBound(){
        String thread=UUID.randomUUID().toString();
        var input=AiCopilotProtocol.input(new AiCopilotProtocol.PreviewRequest(UUID.randomUUID().toString(),"SQL నేర్చుకోవడం ఎలా? आगे क्या करूँ?","MIXED",false,false,"HOME",true,null,null,null,null,null,null,thread,2L,"SQL अभ्यास"));
        var context=Map.<String,Object>of("status","AVAILABLE","count",2);
        var prior=Map.<String,Object>of("orderedHistoricalAnswers",List.of(Map.of("historicalAiAnswerExcerpt","Java basics"),Map.of("historicalAiAnswerExcerpt","SQL fundamentals"),Map.of("historicalAiAnswerExcerpt","Learn joins"),Map.of("historicalAiAnswerExcerpt","Try projects")),"studentConfirmedSummary","SQL अभ्यास","_localThreadRefs",List.of());
        var prompt=AiCopilotProtocol.prompt("owner",CentralAiPolicy.MODEL,input,null,context,prior);
        assertEquals("copilot-safe-v4",prompt.input().version());
        assertTrue(GroqAiProvider.requestBody(config(),prompt).getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=4096);
    }
    @Test void everyExternalFeatureAndLanguageGetsSharedConciseExactInstructions(){
        for(var feature:AiCopilotProtocol.Feature.values())for(String language:AiCopilotProtocol.LANGUAGES){
            var input=AiCopilotProtocol.input(new AiCopilotProtocol.PreviewRequest(UUID.randomUUID().toString(),"What should I practice next?",language,false,false,feature.name(),false,null,null,null,null,null));
            var p=AiCopilotProtocol.prompt("fictional-owner",CentralAiPolicy.MODEL,input,null);
            assertTrue(p.systemInstruction().contains("aim under 550 characters; hard limit 1800"));
            assertTrue(p.systemInstruction().contains("nextSteps as 3 or fewer short, distinct points"));
            assertTrue(p.systemInstruction().contains("hard limit 200"));
            assertTrue(p.systemInstruction().contains("uncertainties only for relevant missing facts (0 to 3 points)"));
            var wire=GroqAiProvider.requestBody(config(),p);
            assertTrue(wire.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=4096);
            assertEquals(p.systemInstruction(),new ObjectMapper().readTree(wire).get("messages").get(0).get("content").asText());
            assertEquals(p.userPayload(),new ObjectMapper().readTree(wire).get("messages").get(1).get("content").asText());
        }
    }
}

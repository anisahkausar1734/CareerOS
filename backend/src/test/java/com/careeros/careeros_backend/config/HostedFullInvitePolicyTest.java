package com.careeros.careeros_backend.config;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import java.time.*;import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

public class HostedFullInvitePolicyTest {
    public static MockEnvironment valid(Instant now){
        var env=HostedBetaPolicyTest.valid(now);env.setActiveProfiles("hosted-pilot","hosted-invite-full");env.setProperty("careeros.beta.enabled","false");env.setProperty("careeros.full-invite.enabled","true");env.setProperty("careeros.release.mode","hosted-invite-full");
        for(String f:List.of("privacy-review-ack","full-data-drill-ack","deterministic-features-ack","hosted-email-drill-ack","operator-retention-ack"))env.setProperty("careeros.full-invite."+f,"true");
        env.setProperty("spring.mongodb.uri","mongodb+srv://fixture:synthetic@cluster.example.mongodb.net/careeros_hosted_full_smoke?tls=true&w=majority&timeoutms=5000&serverselectiontimeoutms=5000&connecttimeoutms=5000&sockettimeoutms=5000");
        return env;
    }
    @Test void separatelyOptedInWithFullPrivacyAndExplicitCapabilities(){
        Instant now=Instant.now();var p=HostedPilotPolicy.from(valid(now)).beta();assertTrue(p.enabled());assertTrue(p.full());assertEquals("full-v1",p.privacyVersion());assertTrue(p.features().containsAll(List.of("profile","projects","resume-private","interview-sessions","applications","export","withdraw")));assertFalse(p.features().contains("ai"));
        var restricted=HostedBetaPolicy.from(HostedBetaPolicyTest.valid(now));assertFalse(restricted.full());assertEquals("beta-v1",restricted.privacyVersion());assertFalse(restricted.features().contains("resume-private"));assertFalse(HostedBetaPolicy.from(new MockEnvironment()).enabled());
    }
    @Test void wrongProfileMixGatesDbAndPaidProvidersFailClosed(){
        Instant now=Instant.now();for(String key:List.of("privacy-review-ack","full-data-drill-ack","deterministic-features-ack","hosted-email-drill-ack","operator-retention-ack"))assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid(now).withProperty("careeros.full-invite."+key,"false")));
        for(var kv:Map.of("careeros.beta.enabled","true","careeros.full-invite.enabled","false","careeros.release.mode","hosted-invite-beta","careeros.ai.enabled","true","JSEARCH_FREE_PLAN_CONFIRMED","true","careeros.hosted-pilot.synthetic-ack","true","careeros.production.enabled","true").entrySet())assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid(now).withProperty(kv.getKey(),kv.getValue())),kv.getKey());
        var mixed=valid(now);mixed.setActiveProfiles("hosted-pilot","hosted-invite-full","hosted-invite-beta");assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(mixed));
        for(String db:List.of("careeros_hosted_beta_smoke","careeros_staging","careeros_hosted_synthetic_v_smoke","careeros_hosted_full_"+"x".repeat(18)))assertThrows(IllegalStateException.class,()->HostedPilotPolicy.from(valid(now).withProperty("spring.mongodb.uri","mongodb+srv://fixture:synthetic@cluster.example.mongodb.net/"+db+"?tls=true&w=majority&timeoutms=5000&serverselectiontimeoutms=5000&connecttimeoutms=5000&sockettimeoutms=5000")));
    }
    @Test void activeFixedExpiryAndAccountPermit(){
        Instant now=Instant.now();var clock=new java.util.concurrent.atomic.AtomicReference<>(now);Clock moving=new Clock(){public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId z){return this;}public Instant instant(){return clock.get();}};var policy=HostedBetaPolicy.from(valid(now),moving);
        assertTrue(policy.permitsAddress(HostedBetaPolicyTest.EMAIL));assertFalse(policy.permitsAddress("unknown@fixture-college.edu"));assertTrue(policy.acceptsInvite(HostedBetaPolicyTest.EMAIL,HostedBetaPolicyTest.TOKEN));clock.set(policy.expiresAt());assertFalse(policy.active());assertFalse(policy.permitsAddress(HostedBetaPolicyTest.EMAIL));assertFalse(policy.acceptsInvite(HostedBetaPolicyTest.EMAIL,HostedBetaPolicyTest.TOKEN));
    }
    @Test void emailAllowlistExpiresAndNeverLeaksOrEnablesOutsideFullMode(){
        Instant now=Instant.now();var instant=new java.util.concurrent.atomic.AtomicReference<>(now);
        Clock clock=new Clock(){public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId z){return this;}public Instant instant(){return instant.get();}};
        var p=HostedBetaPolicy.from(valid(now).withProperty("careeros.full-invite.email-allowlisted-signup","true"),clock);
        assertTrue(p.emailAllowlistedSignup());assertTrue(p.permitsAddress(HostedBetaPolicyTest.EMAIL));assertFalse(p.permitsAddress("unknown@fixture-college.edu"));
        instant.set(p.expiresAt());assertFalse(p.active());assertFalse(p.permitsAddress(HostedBetaPolicyTest.EMAIL));
    }
}

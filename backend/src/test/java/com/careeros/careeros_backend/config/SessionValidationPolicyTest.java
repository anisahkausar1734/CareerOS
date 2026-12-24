package com.careeros.careeros_backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;

class SessionValidationPolicyTest {
    static MockEnvironment valid(){
        var e=new MockEnvironment().withProperty("careeros.session-validation.enabled","true")
            .withProperty("careeros.session-validation.synthetic-ack","true")
            .withProperty("careeros.release.mode","session-validation")
            .withProperty("server.address","127.0.0.1").withProperty("server.port","18081")
            .withProperty("careeros.session-validation.accounts","session-a@example.test,session-b@example.test")
            .withProperty("spring.mongodb.uri","mongodb://127.0.0.1:37017/careeros_session_validation_fixture_a?serverSelectionTimeoutMS=2000&connectTimeoutMS=2000&socketTimeoutMS=2000");
        e.setActiveProfiles("session-validation");return e;
    }
    @Test void defaultOffAndOnlyDedicatedSyntheticFixtures(){
        assertFalse(SessionValidationPolicy.from(new MockEnvironment()).enabled());
        var policy=SessionValidationPolicy.from(valid());
        assertTrue(policy.enabled());assertTrue(policy.permitsAddress(SessionValidationPolicy.ACCOUNT_A));
        assertFalse(policy.permitsAddress("someone@example.test"));assertFalse(policy.permitsAddress("real@example.com"));
        assertEquals(1200,policy.idleSeconds());
    }
    @Test void denyExternalLiveAndDefaultMongoTargetsOrUnsafeOverrides(){
        for(String uri:new String[]{
            "mongodb://127.0.0.1:27017/careeros_session_validation_fixture_a?serverSelectionTimeoutMS=2000&connectTimeoutMS=2000&socketTimeoutMS=2000",
            "mongodb://127.0.0.1:37017/careeros_staging?serverSelectionTimeoutMS=2000&connectTimeoutMS=2000&socketTimeoutMS=2000",
            "mongodb://127.0.0.1:37017/careeros_session_validation_fixture_a",
            "mongodb+srv://fixture:fake@cluster.example.mongodb.net/careeros_session_validation_fixture_a",
            "mongodb://external.example.test:37017/careeros_session_validation_fixture_a?serverSelectionTimeoutMS=2000&connectTimeoutMS=2000&socketTimeoutMS=2000"})
            assertThrows(IllegalStateException.class,()->SessionValidationPolicy.from(valid().withProperty("spring.mongodb.uri",uri)));
        assertThrows(IllegalStateException.class,()->SessionValidationPolicy.from(valid().withProperty("spring.mongodb.database","other")));
        assertThrows(IllegalStateException.class,()->SessionValidationPolicy.from(valid().withProperty("server.address","0.0.0.0")));
        assertThrows(IllegalStateException.class,()->SessionValidationPolicy.from(valid().withProperty("server.servlet.session.cookie.secure","true")));
        assertThrows(IllegalStateException.class,()->SessionValidationPolicy.from(valid().withProperty("careeros.session-validation.idle-seconds","1201")));
    }
    @Test void rejectCombiningModesOrUnverifiedBypassAndMissingAck(){
        for(String key:new String[]{"careeros.hosted-pilot.enabled","careeros.mail-validation.enabled","careeros.auth.mailpit-enabled","careeros.auth.allow-unverified-local","careeros.privacy.single-instance-erase","careeros.production.enabled"})
            assertThrows(IllegalStateException.class,()->SessionValidationPolicy.from(valid().withProperty(key,"true")));
        assertThrows(IllegalStateException.class,()->SessionValidationPolicy.from(valid().withProperty("careeros.session-validation.synthetic-ack","false")));
        assertThrows(IllegalStateException.class,()->SessionValidationPolicy.from(valid().withProperty("careeros.session-validation.accounts","session-a@example.test,other@example.test")));
        MockEnvironment combined=valid();combined.addActiveProfile("hosted-pilot");assertThrows(IllegalStateException.class,()->SessionValidationPolicy.from(combined));
    }
}

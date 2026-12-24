package com.careeros.careeros_backend.config;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;
class SyntheticErasurePolicyTest {
    static final String URI="mongodb://127.0.0.1:37018/careeros_privacy_validation_fixture123?serverSelectionTimeoutMS=2000&connectTimeoutMS=2000&socketTimeoutMS=2000";
    static MockEnvironment fixture(){
        var env=new MockEnvironment().withProperty("careeros.privacy.single-instance-erase","true").withProperty("careeros.privacy.synthetic-ack","true")
            .withProperty("careeros.release.mode","privacy-validation").withProperty("server.address","127.0.0.1").withProperty("server.port","18082").withProperty("spring.mongodb.uri",URI);
        env.setActiveProfiles("privacy-validation");return env;
    }
    @Test void defaultOffAndOldFlagAloneFailsClosed(){
        assertFalse(SyntheticErasurePolicy.from(new MockEnvironment()).enabled());
        assertThrows(IllegalStateException.class,()->SyntheticErasurePolicy.from(new MockEnvironment().withProperty("careeros.privacy.single-instance-erase","true")));
        assertTrue(SyntheticErasurePolicy.from(fixture()).enabled());ReleaseModePolicy.validate(fixture(),false);
        assertTrue(SyntheticErasurePolicy.fixtureEmail("synthetic@example.test"));
        assertFalse(SyntheticErasurePolicy.fixtureEmail("synthetic@example.com"));
        assertFalse(SyntheticErasurePolicy.fixtureEmail("person@gmail.com"));
    }
    @Test void refusesLiveRemoteDefaultDatabasesAndMixedModes(){
        for(String uri:new String[]{"mongodb+srv://fake:fake@example.test/careeros_privacy_validation_fixture123",
            URI.replace("37018","27017"), URI.replace("127.0.0.1","external.example.test"), URI.replace("careeros_privacy_validation_fixture123","careeros_staging")})
            assertThrows(IllegalStateException.class,()->SyntheticErasurePolicy.from(fixture().withProperty("spring.mongodb.uri",uri)));
        for(String flag:new String[]{"careeros.hosted-pilot.enabled","careeros.mail-validation.enabled","careeros.session-validation.enabled","careeros.production.enabled","careeros.auth.mailpit-enabled"})
            assertThrows(IllegalStateException.class,()->SyntheticErasurePolicy.from(fixture().withProperty(flag,"true")));
        assertThrows(IllegalStateException.class,()->SyntheticErasurePolicy.from(fixture().withProperty("careeros.auth.local-test-emails","real@example.com")));
        assertThrows(IllegalStateException.class,()->SyntheticErasurePolicy.from(fixture().withProperty("careeros.privacy.synthetic-ack","false")));
        var mixed=fixture();mixed.addActiveProfile("hosted-pilot");assertThrows(IllegalStateException.class,()->SyntheticErasurePolicy.from(mixed));
    }
}

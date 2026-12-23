package com.careeros.careeros_backend.config;
import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.security.LocalAccountPolicy;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;
import java.util.Set;

class MailValidationPolicyTest {
    // Literal fixtures are parse-only. No actual email or network connection is attempted.
    static MockEnvironment valid(){
        MockEnvironment e=new MockEnvironment();
        e.setActiveProfiles("mail-validation");
        return e.withProperty("careeros.mail-validation.enabled","true")
            .withProperty("careeros.mail-validation.controlled-recipient-ack","true")
            .withProperty("careeros.mail-validation.verified-sender-ack","true")
            .withProperty("careeros.mail-validation.free-plan-ack","true")
            .withProperty("careeros.mail-validation.privacy-settings-ack","true")
            .withProperty("careeros.mail-validation.sender","sender@fixture-college.edu")
            .withProperty("careeros.mail-validation.recipients","mailbox@fixture-college.edu")
            .withProperty("careeros.mail-validation.api-key","fictional-key")
            .withProperty("spring.mongodb.uri","mongodb+srv://fake:synthetic@cluster.example.mongodb.net/careeros_mail_validation_fixture?tls=true");
    }
    @Test void defaultOffAndOrdinaryAccountsUnchanged(){
        assertFalse(MailValidationPolicy.from(new MockEnvironment()).enabled());
        assertTrue(MailValidationPolicy.from(new MockEnvironment()).permitsAddress("any@example.test"));
        assertThrows(IllegalStateException.class,()->MailValidationPolicy.from(valid().withProperty("careeros.mail-validation.enabled","false")));
        MockEnvironment wrong=valid();wrong.setActiveProfiles("local");
        assertThrows(IllegalStateException.class,()->MailValidationPolicy.from(wrong));
    }
    @Test void rejectsUnsafeSettings(){
        for(var key:Set.of("careeros.auth.mailpit-enabled","careeros.auth.allow-unverified-local","careeros.privacy.single-instance-erase","careeros.hosted-pilot.enabled"))
            assertThrows(IllegalStateException.class,()->MailValidationPolicy.from(valid().withProperty(key,"true")));
        for(var key:Set.of("controlled-recipient-ack","verified-sender-ack","free-plan-ack","privacy-settings-ack"))
            assertThrows(IllegalStateException.class,()->MailValidationPolicy.from(valid().withProperty("careeros.mail-validation."+key,"false")));
        assertThrows(IllegalStateException.class,()->MailValidationPolicy.from(valid().withProperty("server.address","0.0.0.0")));
        assertThrows(IllegalStateException.class,()->MailValidationPolicy.from(valid().withProperty("careeros.mail-validation.api-key","")));
        assertThrows(IllegalStateException.class,()->MailValidationPolicy.from(valid().withProperty("careeros.mail-validation.sender","sender@example.com")));
        for(var bad:Set.of("test@example.test","student@example.org","mail@sub.example.com","mail@host.invalid","mail@host.local","one@fixture.edu,two@fixture.edu,three@fixture.edu,four@fixture.edu"))
            assertThrows(IllegalStateException.class,()->MailValidationPolicy.from(valid().withProperty("careeros.mail-validation.recipients",bad)));
        MockEnvironment mixed=valid();mixed.setActiveProfiles("mail-validation","hosted-pilot");
        assertThrows(IllegalStateException.class,()->MailValidationPolicy.from(mixed));
    }
    @Test void validatesDedicatedTlsDatabaseWithoutResolution(){
        for(var uri:Set.of("mongodb://localhost/careeros_mail_validation_test","mongodb+srv://fake:synthetic@cluster.example.mongodb.net/careeros_staging","mongodb+srv://fake:synthetic@cluster.example.mongodb.net/careeros_mail_validation_fixture?tls=false","mongodb+srv://fake:synthetic@cluster.example.mongodb.net/careeros_mail_validation_fixture?tlsAllowInvalidCertificates=true"))
            assertThrows(IllegalStateException.class,()->MailValidationPolicy.from(valid().withProperty("spring.mongodb.uri",uri)));
        assertThrows(IllegalStateException.class,()->MailValidationPolicy.from(valid().withProperty("spring.mongodb.database","other")));
        assertThrows(IllegalStateException.class,()->MailValidationPolicy.from(valid().withProperty("spring.data.mongodb.uri","mongodb://localhost/other")));
        assertTrue(MailValidationPolicy.from(valid()).enabled());
    }
    @Test void onlyApprovedVerifiedAccountsCanLogin(){
        var policy=new LocalAccountPolicy("127.0.0.1",false,"");
        policy.configureMailValidation(valid());
        assertEquals(Set.of("mailbox@fixture-college.edu"),policy.mailValidationRecipients());
        assertTrue(policy.permits(User.builder().email("MAILBOX@fixture-college.edu").isEmailVerified(true).build()));
        assertFalse(policy.permits(User.builder().email("mailbox@fixture-college.edu").isEmailVerified(false).build()));
        assertFalse(policy.permits(User.builder().email("other@fixture-college.edu").isEmailVerified(true).build()));
        assertFalse(policy.permitsMailValidationAddress("other@fixture-college.edu"));
        assertFalse(policy.toString().contains("mailbox@"));
    }
}

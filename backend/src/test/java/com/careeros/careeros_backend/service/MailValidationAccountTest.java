package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.dto.*;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.LocalAccountPolicy;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import java.util.Optional;
import java.util.Set;

class MailValidationAccountTest {
    private LocalAccountPolicy policy(){
        var env=new MockEnvironment();
        env.setActiveProfiles("mail-validation");
        env.withProperty("careeros.mail-validation.enabled","true")
          .withProperty("careeros.mail-validation.controlled-recipient-ack","true")
          .withProperty("careeros.mail-validation.verified-sender-ack","true")
          .withProperty("careeros.mail-validation.free-plan-ack","true")
          .withProperty("careeros.mail-validation.privacy-settings-ack","true")
          .withProperty("careeros.mail-validation.sender","sender@fixture-college.edu")
          .withProperty("careeros.mail-validation.recipients","mailbox@fixture-college.edu")
          .withProperty("careeros.mail-validation.api-key","fictional-key")
          .withProperty("spring.mongodb.uri","mongodb+srv://fake:synthetic@cluster.example.mongodb.net/careeros_mail_validation_fixture?tls=true");
        var p=new LocalAccountPolicy("127.0.0.1",false,"");p.configureMailValidation(env);return p;
    }
    @Test void unapprovedSignupAndLoginDoNotAccessUserRepository(){
        var users=mock(UserRepository.class);var encoder=mock(PasswordEncoder.class);var actions=mock(AccountActionsService.class);
        when(encoder.encode(anyString())).thenReturn("fictional-hash");
        var auth=new AuthService(users,encoder,policy(),actions);
        var denied=SignupRequest.builder().email("other@fixture-college.edu").password("synthetic-password").build();
        var result=auth.signup(denied);
        assertTrue(result.isSuccess());
        assertThrows(ResponseStatusException.class,()->auth.login(LoginRequest.builder().email(denied.getEmail()).password(denied.getPassword()).build()));
        verifyNoInteractions(users,actions);
    }
    @Test void unapprovedVerificationResetAndTokensDoNotAccessAccount(){
        var users=mock(UserRepository.class);var tokens=mock(AccountTokenStore.class);var credentials=mock(AccountCredentialStore.class);
        var mail=mock(AccountMailDelivery.class);var encoder=mock(PasswordEncoder.class);
        var actions=new AccountActionsService(users,tokens,credentials,mail,encoder,policy());
        actions.requestVerification("other@fixture-college.edu");actions.requestReset("other@fixture-college.edu");
        verifyNoInteractions(users,tokens,credentials,mail);
        when(tokens.consume(eq("VERIFY"),anyString(),any(),eq(Set.of("mailbox@fixture-college.edu")))).thenReturn(Optional.empty());
        assertThrows(ResponseStatusException.class,()->actions.verify("A".repeat(43),"synthetic-password"));
        verify(tokens).consume(eq("VERIFY"),anyString(),any(),eq(Set.of("mailbox@fixture-college.edu")));
        verifyNoInteractions(users,credentials,mail);
    }
}

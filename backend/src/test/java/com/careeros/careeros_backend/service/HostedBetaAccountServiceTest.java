package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.config.HostedBetaPolicy;
import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.*;
import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.junit.jupiter.api.*;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class HostedBetaAccountServiceTest {
    final String EMAIL=com.careeros.careeros_backend.config.HostedBetaPolicyTest.EMAIL,OTHER="other@fixture-college.edu",TOKEN=com.careeros.careeros_backend.config.HostedBetaPolicyTest.TOKEN,DIGEST=AuthDigests.sha256(TOKEN),VERSION=HostedBetaPolicy.PRIVACY_VERSION;
    final Instant initial=Instant.now();
    final java.util.concurrent.atomic.AtomicReference<Instant> time=new java.util.concurrent.atomic.AtomicReference<>(initial);
    final Clock clock=new Clock(){public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId z){return this;}public Instant instant(){return time.get();}};
    final HostedBetaPolicy policy=com.careeros.careeros_backend.config.HostedBetaPolicyTest.fixture(initial,clock);
    final MongoTemplate mongo=mock(MongoTemplate.class);
    final UserRepository users=mock(UserRepository.class);
    final PasswordEncoder passwords=mock(PasswordEncoder.class);
    final AccountActionsService actions=mock(AccountActionsService.class);
    final LocalAccountPolicy accounts=new LocalAccountPolicy("127.0.0.1",false,"");
    final HostedBetaAccountService service=new HostedBetaAccountService(policy,mongo,users,passwords,actions,accounts);
    @BeforeEach void setup(){

        ReflectionTestUtils.setField(accounts,"beta",policy);
    }
    @AfterEach void clear(){OwnerTestContext.clear();}
    HostedBetaAccountService.Signup signup(String email,String token,boolean adult,String version){return new HostedBetaAccountService.Signup(email,"Fictional Student",token,adult,version);}
    @Test void consentAndInviteBeforeStorageOrPasswordHash(){
        for(var request:List.of(signup(EMAIL,TOKEN,false,VERSION),signup(EMAIL,TOKEN,true,"old"),signup(OTHER,TOKEN,true,VERSION),signup(EMAIL,"b".repeat(64),true,VERSION)))
            assertThrows(ResponseStatusException.class,()->service.signup(request));
        verifyNoInteractions(mongo,users,passwords,actions);
        time.set(policy.expiresAt());assertFalse(service.status().enabled());assertThrows(ResponseStatusException.class,()->service.signup(signup(EMAIL,TOKEN,true,VERSION)));
        verifyNoInteractions(mongo,users,passwords,actions);
    }
    @Test void exactInviteReservationOneWinnerAndNoPlainToken()throws Exception{
        when(passwords.encode(anyString())).thenReturn("synthetic-pending-hash");
        Set<String> seen=ConcurrentHashMap.newKeySet();
        when(mongo.insert(any(Document.class),eq(HostedBetaAccountService.CLAIMS))).thenAnswer(i->{Document doc=i.getArgument(0);assertEquals(AuthDigests.sha256("beta-invite|"+EMAIL),doc.get("_id"));assertEquals(DIGEST,doc.get("inviteDigest"));assertEquals(AuthDigests.sha256(EMAIL),doc.get("recipientHash"));assertFalse(doc.toJson().contains(TOKEN));assertFalse(doc.toJson().contains(EMAIL));if(!seen.add(doc.getString("_id")))throw new org.springframework.dao.DuplicateKeyException("fixture");return doc;});
        var executor=Executors.newFixedThreadPool(2);
        try{
            Callable<Boolean> attempt=()->{try{service.signup(signup(EMAIL,TOKEN,true,VERSION));return true;}catch(ResponseStatusException e){return false;}};
            var a=executor.submit(attempt);var b=executor.submit(attempt);assertNotEquals(a.get(10,TimeUnit.SECONDS),b.get(10,TimeUnit.SECONDS));
        }finally{executor.shutdownNow();}
        var capture=org.mockito.ArgumentCaptor.forClass(User.class);verify(users).insert(capture.capture());User saved=capture.getValue();
        assertEquals("STUDENT",saved.getRole());assertFalse(saved.getIsEmailVerified());assertTrue(saved.getIsActive());assertEquals(VERSION,saved.getBetaPrivacyVersion());assertEquals(saved.getBetaAdultAcceptedAt(),saved.getBetaConsentAt());assertEquals("synthetic-pending-hash",saved.getPassword());
        verify(actions).requestVerification(EMAIL);verify(passwords).encode(matches("[A-Za-z0-9_-]{43}"));
        assertTrue(accounts.permitsPending(saved));assertFalse(accounts.permits(saved));saved.setIsEmailVerified(true);assertTrue(accounts.permits(saved));saved.setBetaPrivacyVersion("old");assertFalse(accounts.permits(saved));assertFalse(accounts.permitsPending(saved));
    }
    @Test void withdrawalOnlyExactOwnerVersionAndPassword(){
        Instant now=Instant.now().minusSeconds(1);
        User u=User.builder().id("owner").email(EMAIL).isActive(true).isEmailVerified(true).authVersion(2L).ownershipSchema(1).betaPrivacyVersion(VERSION).betaConsentAt(now).betaAdultAcceptedAt(now).password("synthetic-hash").build();
        OwnerTestContext.bind(u);when(users.findById("owner")).thenReturn(Optional.of(u));when(passwords.matches("correct-password","synthetic-hash")).thenReturn(true);
        assertThrows(ResponseStatusException.class,()->service.withdraw(EMAIL,new HostedBetaAccountService.Withdrawal("wrong","WITHDRAW")));verify(mongo,never()).updateFirst(any(Query.class),any(Update.class),eq(User.class));
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(User.class))).thenReturn(UpdateResult.acknowledged(1,1L,null));
        service.withdraw(EMAIL,new HostedBetaAccountService.Withdrawal("correct-password","WITHDRAW"));
        verify(mongo).updateFirst(argThat(q->"owner".equals(q.getQueryObject().get("_id"))&&EMAIL.equals(q.getQueryObject().get("email"))&&Long.valueOf(2).equals(q.getQueryObject().get("authVersion"))),argThat(v->Boolean.FALSE.equals(((Document)v.getUpdateObject().get("$set")).get("isActive"))&&Boolean.TRUE.equals(((Document)v.getUpdateObject().get("$set")).get("deletionPending"))),eq(User.class));
        verify(mongo).remove(argThat(q->EMAIL.equals(q.getQueryObject().get("email"))&&"owner".equals(q.getQueryObject().get("accountId"))),eq("account_tokens"));
    }
    @Test void verificationAndRecoveryCannotUseMissingOrOldBetaConsent(){
        var tokens=mock(AccountTokenStore.class);var credentials=mock(AccountCredentialStore.class);var mail=mock(AccountMailDelivery.class);
        var flow=new AccountActionsService(users,tokens,credentials,mail,passwords,accounts);
        User u=User.builder().id("owner").email(EMAIL).isActive(true).isEmailVerified(false).authVersion(0L).ownershipSchema(1).password(null).build();
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(u));when(mail.availableFor(EMAIL)).thenReturn(true);
        flow.requestVerification(EMAIL);flow.requestVerification(OTHER);verifyNoInteractions(tokens,mail,credentials);
        Instant now=Instant.now().minusSeconds(1);u.setBetaConsentAt(now);u.setBetaAdultAcceptedAt(now);u.setBetaPrivacyVersion(VERSION);
        flow.requestVerification(EMAIL);
        verify(tokens).issue(eq(EMAIL),eq("owner"),eq("VERIFY"),matches("[a-f0-9]{64}"),eq(0L),any(Instant.class));
        verify(mail).send(eq(EMAIL),eq("VERIFY"),matches("[A-Za-z0-9_-]{43}"));
        String code="a".repeat(43);var consumed=new com.careeros.careeros_backend.model.AccountToken("fixture",EMAIL,"owner","VERIFY",AuthDigests.sha256(code),0L,now.plusSeconds(60));
        when(tokens.consume(eq("VERIFY"),eq(AuthDigests.sha256(code)),any(Instant.class),eq(Set.of(EMAIL)))).thenReturn(Optional.of(consumed));
        u.setBetaPrivacyVersion("old");assertThrows(ResponseStatusException.class,()->flow.verify(code,"FictionalPassword123!"));verifyNoInteractions(credentials);
        u.setBetaPrivacyVersion(VERSION);when(passwords.encode("FictionalPassword123!")).thenReturn("synthetic-hash");when(credentials.replace("owner",0L,"synthetic-hash",true)).thenReturn(true);
        flow.verify(code,"FictionalPassword123!");verify(credentials).replace("owner",0L,"synthetic-hash",true);
    }
    @Test void expiredInvalidAndReplayedVerificationCodesNeverReplaceCredential(){
        var tokens=mock(AccountTokenStore.class);var credentials=mock(AccountCredentialStore.class);var mail=mock(AccountMailDelivery.class);
        var flow=new AccountActionsService(users,tokens,credentials,mail,passwords,accounts);
        Instant now=Instant.now();User pending=User.builder().id("owner").email(EMAIL).isActive(true).isEmailVerified(false).authVersion(0L).ownershipSchema(1).betaPrivacyVersion(VERSION).betaAdultAcceptedAt(now.minusSeconds(1)).betaConsentAt(now.minusSeconds(1)).password(null).build();
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(pending));
        assertThrows(ResponseStatusException.class,()->flow.verify("invalid", "FictionalPassword123!"));
        assertThrows(ResponseStatusException.class,()->flow.verify("x".repeat(43), "FictionalPassword123!"));
        String expiredCode="e".repeat(43);
        when(tokens.consume(eq("VERIFY"),eq(AuthDigests.sha256(expiredCode)),any(Instant.class),eq(Set.of(EMAIL)))).thenReturn(Optional.empty());
        assertThrows(ResponseStatusException.class,()->flow.verify(expiredCode,"FictionalPassword123!"));
        String replayedCode="r".repeat(43);
        when(tokens.consume(eq("VERIFY"),eq(AuthDigests.sha256(replayedCode)),any(Instant.class),eq(Set.of(EMAIL)))).thenReturn(Optional.empty());
        assertThrows(ResponseStatusException.class,()->flow.verify(replayedCode,"FictionalPassword123!"));
        verify(credentials,never()).replace(anyString(),anyLong(),anyString(),anyBoolean());
        verify(passwords,never()).encode(anyString());
    }
    @Test void validCodeCanSetPasswordOnceAndReplayCannotReplaceIt(){
        var tokens=mock(AccountTokenStore.class);var credentials=mock(AccountCredentialStore.class);var mail=mock(AccountMailDelivery.class);
        var flow=new AccountActionsService(users,tokens,credentials,mail,passwords,accounts);Instant now=Instant.now().minusSeconds(1);
        User pending=User.builder().id("owner").email(EMAIL).isActive(true).isEmailVerified(false).authVersion(0L).ownershipSchema(1).betaPrivacyVersion(VERSION).betaAdultAcceptedAt(now).betaConsentAt(now).password(null).build();
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(pending));String code="v".repeat(43);
        var consumed=new com.careeros.careeros_backend.model.AccountToken("fixture",EMAIL,"owner","VERIFY",AuthDigests.sha256(code),0L,Instant.now().plusSeconds(60));
        when(tokens.consume(eq("VERIFY"),eq(AuthDigests.sha256(code)),any(Instant.class),eq(Set.of(EMAIL)))).thenReturn(Optional.of(consumed),Optional.empty());
        when(passwords.encode("FictionalPassword123!")).thenReturn("synthetic-hash");when(credentials.replace("owner",0L,"synthetic-hash",true)).thenReturn(true);
        flow.verify(code,"FictionalPassword123!");
        assertThrows(ResponseStatusException.class,()->flow.verify(code,"DifferentPassword123!"));
        verify(credentials,times(1)).replace("owner",0L,"synthetic-hash",true);
        verify(passwords,never()).encode("DifferentPassword123!");
    }
    @Test void disabledOrExpiredConsentCannotAuthenticateOrRecover(){
        User u=User.builder().email(EMAIL).isActive(true).isEmailVerified(true).build();
        assertFalse(accounts.permitsPending(u));assertFalse(accounts.permits(u));
        var now=Instant.now().minusSeconds(1);u.setBetaAdultAcceptedAt(now);u.setBetaConsentAt(now);u.setBetaPrivacyVersion(VERSION);assertTrue(accounts.permits(u));
        u.setBetaConsentAt(policy.startsAt().minusSeconds(1));u.setBetaAdultAcceptedAt(u.getBetaConsentAt());assertFalse(accounts.permits(u));
        u.setBetaConsentAt(now);u.setBetaAdultAcceptedAt(now);
        time.set(policy.expiresAt());assertFalse(accounts.permitsPending(u));assertFalse(accounts.permits(u));
    }
}

package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.config.*;
import com.careeros.careeros_backend.dto.*;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.*;
import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class HostedApprovedEmailSignupTest {
    static final String EMAIL=HostedBetaPolicyTest.EMAIL, SECOND="second@fixture-college.edu", UNKNOWN="unknown@fixture-college.edu", PASSWORD="FictionalPassword123!";
    @Test void approvedEmailOnlyModeIsExplicitAndNeverExposesRecipients(){
        var legacy=HostedFullInvitePolicyTest.valid(Instant.now());
        assertFalse(HostedBetaPolicy.from(legacy).emailAllowlistedSignup());
        var enabled=HostedFullInvitePolicyTest.valid(Instant.now()).withProperty("careeros.full-invite.email-allowlisted-signup","true");
        assertTrue(HostedBetaPolicy.from(enabled).emailAllowlistedSignup());
        assertThrows(IllegalStateException.class,()->HostedBetaPolicy.from(HostedBetaPolicyTest.valid(Instant.now()).withProperty("careeros.full-invite.email-allowlisted-signup","true")));
        assertThrows(IllegalStateException.class,()->HostedBetaPolicy.from(HostedFullInvitePolicyTest.valid(Instant.now()).withProperty("careeros.full-invite.email-allowlisted-signup","unexpected")));
        var service=new HostedBetaAccountService(HostedBetaPolicy.from(enabled),mock(MongoTemplate.class),mock(UserRepository.class),new BCryptPasswordEncoder(4),mock(AccountActionsService.class),new LocalAccountPolicy("127.0.0.1",false,""));
        var status=new tools.jackson.databind.ObjectMapper().writeValueAsString(service.status());
        assertTrue(status.contains("\"emailAllowlistedSignup\":true"));assertFalse(status.contains(EMAIL));assertFalse(status.contains(HostedBetaPolicyTest.TOKEN));assertFalse(status.contains(HostedBetaPolicyTest.digest(HostedBetaPolicyTest.TOKEN)));
    }
    @Test void unknownDuplicateAndConcurrentSignupNeverOverwriteOrResendAndMailboxOwnerControlsConsent(){
        var env=HostedFullInvitePolicyTest.valid(Instant.now()).withProperty("careeros.full-invite.email-allowlisted-signup","true")
            .withProperty("careeros.beta.invites",EMAIL+"="+HostedBetaPolicyTest.digest(HostedBetaPolicyTest.TOKEN)+","+SECOND+"="+HostedBetaPolicyTest.digest("b3".repeat(32)));
        var beta=HostedBetaPolicy.from(env);var policy=new LocalAccountPolicy("127.0.0.1",false,"");ReflectionTestUtils.setField(policy,"beta",beta);
        var mongo=mock(MongoTemplate.class);var users=mock(UserRepository.class);var mail=mock(AccountMailDelivery.class);
        var passwords=new BCryptPasswordEncoder(4);var rows=new ConcurrentHashMap<String,User>();var claims=ConcurrentHashMap.<String>newKeySet();var tokens=new ConcurrentHashMap<String,AccountToken>();var delivered=new ConcurrentHashMap<String,String>();
        when(mongo.insert(any(Document.class),eq(HostedBetaAccountService.CLAIMS))).thenAnswer(i->{Document doc=i.getArgument(0);if(!claims.add(doc.getString("_id")))throw new org.springframework.dao.DuplicateKeyException("fixture");return doc;});
        when(users.insert(any(User.class))).thenAnswer(i->{User u=i.getArgument(0);u.setId(UUID.randomUUID().toString());if(rows.putIfAbsent(u.getEmail(),u)!=null)throw new org.springframework.dao.DuplicateKeyException("fixture");return u;});
        when(users.findByEmail(anyString())).thenAnswer(i->Optional.ofNullable(rows.get(i.getArgument(0))));
        when(mail.availableFor(anyString())).thenReturn(true);
        doAnswer(i->{delivered.put(i.getArgument(0)+"|"+i.getArgument(1),i.getArgument(2));return null;}).when(mail).send(anyString(),anyString(),anyString());
        when(mongo.save(any(AccountToken.class))).thenAnswer(i->{AccountToken t=i.getArgument(0);tokens.put(t.id(),t);return t;});
        when(mongo.findAndRemove(any(Query.class),eq(AccountToken.class))).thenAnswer(i->{Document q=((Query)i.getArgument(0)).getQueryObject();Instant time=(Instant)((Document)q.get("expiresAt")).get("$gt");
            assertEquals(Set.of(EMAIL,SECOND),new HashSet<>((Collection<?>)((Document)q.get("email")).get("$in")));
            var t=tokens.values().stream().filter(x->x.digest().equals(q.getString("digest"))&&x.purpose().equals(q.getString("purpose"))&&x.expiresAt().isAfter(time)).findFirst().orElse(null);
            return t!=null&&tokens.remove(t.id(),t)?t:null;});
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(User.class))).thenAnswer(i->{
            Document q=((Query)i.getArgument(0)).getQueryObject();User u=rows.get(q.getString("email"));if(u==null)return UpdateResult.acknowledged(0,0L,null);
            assertEquals(u.getId(),q.getString("_id"));assertEquals(u.getPassword(),q.getString("password"));assertEquals(0L,q.get("authVersion"));
            assertEquals(Boolean.FALSE,q.get("isEmailVerified"));assertEquals(Boolean.FALSE,q.get("deletionPending"));assertEquals("STUDENT",q.get("role"));assertEquals(1,q.get("ownershipSchema"));assertEquals("full-v1",q.get("betaPrivacyVersion"));
            assertEquals(u.getBetaSignupAttestedAt(),q.get("betaSignupAttestedAt"));assertTrue(q.containsKey("betaConsentAt"));assertNull(q.get("betaConsentAt"));assertNull(q.get("betaAdultAcceptedAt"));
            Document update=(Document)((Update)i.getArgument(1)).getUpdateObject().get("$set");assertFalse(update.containsKey("betaSignupAttestedAt"));
            if(Boolean.TRUE.equals(u.getIsEmailVerified())||u.getAuthVersion()!=0L)return UpdateResult.acknowledged(0,0L,null);
            u.setPassword(update.getString("password"));u.setFullName(update.getString("fullName"));u.setAuthVersion((Long)update.get("authVersion"));u.setIsEmailVerified(update.getBoolean("isEmailVerified"));u.setBetaAdultAcceptedAt((Instant)update.get("betaAdultAcceptedAt"));u.setBetaConsentAt((Instant)update.get("betaConsentAt"));
            return UpdateResult.acknowledged(1,1L,null);
        });
        var actions=new AccountActionsService(users,new AccountTokenStore(mongo),new AccountCredentialStore(mongo),mail,passwords,policy);
        var service=new HostedBetaAccountService(beta,mongo,users,passwords,actions,policy);
        service.signup(new HostedBetaAccountService.Signup(UNKNOWN,"Fictional unknown",null,true,"full-v1"));
        assertThrows(ResponseStatusException.class,()->service.signup(new HostedBetaAccountService.Signup(EMAIL,"Fictional",null,false,"full-v1")));
        assertThrows(ResponseStatusException.class,()->service.signup(new HostedBetaAccountService.Signup(EMAIL,"Fictional",HostedBetaPolicyTest.TOKEN,true,"full-v1")));
        assertTrue(rows.isEmpty());assertTrue(claims.isEmpty());verifyNoInteractions(mail);
        var x=new HostedBetaAccountService.Signup(EMAIL.toUpperCase(Locale.ROOT),"Pending name",null,true,"full-v1");
        var pool=Executors.newFixedThreadPool(2);
        try{var first=pool.submit(()->service.signup(x));var duplicate=pool.submit(()->service.signup(x));first.get(10,TimeUnit.SECONDS);duplicate.get(10,TimeUnit.SECONDS);}catch(Exception e){throw new AssertionError(e);}finally{pool.shutdownNow();}
        assertEquals(1,rows.size());assertEquals(1,claims.size());verify(mail,times(1)).send(eq(EMAIL),eq("VERIFY"),anyString());
        User pending=rows.get(EMAIL);String placeholder=pending.getPassword();Instant signupAt=pending.getBetaSignupAttestedAt();
        assertNotNull(placeholder);assertNotNull(signupAt);assertNull(pending.getBetaConsentAt());assertNull(pending.getBetaAdultAcceptedAt());assertTrue(policy.permitsPending(pending));assertFalse(policy.permits(pending));
        service.signup(new HostedBetaAccountService.Signup(EMAIL,"Attacker tries replacement",null,true,"full-v1"));assertEquals("Pending name",pending.getFullName());assertEquals(placeholder,pending.getPassword());verify(mail,times(1)).send(eq(EMAIL),eq("VERIFY"),anyString());
        service.signup(new HostedBetaAccountService.Signup(SECOND,"Second recipient",null,true,"full-v1"));assertEquals(2,rows.size());assertEquals(2,claims.size());
        String code=delivered.get(EMAIL+"|VERIFY");assertNotNull(code);assertNotEquals(code,delivered.get(SECOND+"|VERIFY"));
        assertThrows(ResponseStatusException.class,()->actions.verify(code,PASSWORD));
        assertThrows(ResponseStatusException.class,()->actions.verify(code,PASSWORD,"Actual mailbox owner",false,"full-v1"));
        assertThrows(ResponseStatusException.class,()->actions.verify(code,PASSWORD,"Actual mailbox owner",true,"wrong"));
        assertEquals(2,tokens.size());verify(mongo,never()).updateFirst(any(Query.class),any(Update.class),eq(User.class));
        AccountToken old=tokens.values().stream().filter(t->t.email().equals(EMAIL)).findFirst().orElseThrow();tokens.put(old.id(),new AccountToken(old.id(),old.email(),old.accountId(),old.purpose(),old.digest(),old.authVersion(),Instant.now().minusSeconds(1)));
        assertThrows(ResponseStatusException.class,()->actions.verify(code,PASSWORD,"Actual mailbox owner",true,"full-v1"));
        actions.requestVerification(EMAIL);String valid=delivered.get(EMAIL+"|VERIFY");assertNotEquals(code,valid);
        actions.verify(valid,PASSWORD,"Actual mailbox owner",true,"full-v1");
        assertEquals(signupAt,pending.getBetaSignupAttestedAt());assertTrue(pending.getBetaConsentAt().compareTo(signupAt)>=0);assertEquals(pending.getBetaConsentAt(),pending.getBetaAdultAcceptedAt());assertEquals("Actual mailbox owner",pending.getFullName());assertTrue(pending.getIsEmailVerified());assertEquals(1L,pending.getAuthVersion());
        assertFalse(rows.get(SECOND).getIsEmailVerified());assertNull(rows.get(SECOND).getBetaConsentAt());
        assertThrows(ResponseStatusException.class,()->actions.verify(valid,PASSWORD,"Again",true,"full-v1"));
        var auth=new AuthService(users,passwords,policy,actions);assertTrue(auth.login(LoginRequest.builder().email(EMAIL).password(PASSWORD).build()).response().isSuccess());
        assertThrows(ResponseStatusException.class,()->auth.login(LoginRequest.builder().email(SECOND).password(PASSWORD).build()));
        service.signup(new HostedBetaAccountService.Signup(EMAIL,"Again",null,true,"full-v1"));assertEquals("Actual mailbox owner",pending.getFullName());verify(mail,times(2)).send(eq(EMAIL),eq("VERIFY"),anyString());
    }
}

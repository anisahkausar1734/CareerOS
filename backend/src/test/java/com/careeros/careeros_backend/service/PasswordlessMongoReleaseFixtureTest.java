package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.config.*;
import com.careeros.careeros_backend.dto.*;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.*;
import com.mongodb.client.MongoClients;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.IndexOptions;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.repository.support.MongoRepositoryFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@EnabledIfEnvironmentVariable(named="CAREEROS_AUDIT_MONGO_PORT",matches="[0-9]{5}")
class PasswordlessMongoReleaseFixtureTest {
    static final String PASSWORD="FictionalNewPassword123!", NEXT="FictionalResetPassword456!", IGNORED="FictionalIgnoredLegacy123!";
    @Test void realMongoStandardAndFullInviteCredentials() {
        assertEquals("true",System.getenv("GITHUB_ACTIONS"));
        assertEquals("refs/heads/validation-email-allowlist",System.getenv("GITHUB_REF"));
        assertEquals("anisahkausar1734/CareerOS",System.getenv("GITHUB_REPOSITORY"));
        int port=Integer.parseInt(System.getenv("CAREEROS_AUDIT_MONGO_PORT"));assertTrue(port>20000&&port<65536);
        try(var client=MongoClients.create("mongodb://127.0.0.1:"+port+"/?directConnection=true&serverSelectionTimeoutMS=3000")){
            assertTrue(client.listDatabaseNames().into(new ArrayList<>()).stream().allMatch(Set.of("admin","local","config","careeros_audit_context")::contains));
            for(String mode:List.of("standard","invite","email-only")){
                boolean invited=!mode.equals("standard"),emailOnly=mode.equals("email-only");
                String db=emailOnly?"careeros_audit_approved":invited?"careeros_audit_invited":"careeros_audit_standard";
                var mongo=new MongoTemplate(client,db);assertTrue(mongo.getCollectionNames().isEmpty());
                var raw=client.getDatabase(db);
                raw.getCollection("users").createIndex(Indexes.ascending("email"),new IndexOptions().unique(true));
                raw.getCollection("account_tokens").createIndex(Indexes.ascending("digest"),new IndexOptions().unique(true));
                var users=new MongoRepositoryFactory(mongo).getRepository(UserRepository.class);
                var passwords=new BCryptPasswordEncoder(4);var mail=mock(AccountMailDelivery.class);
                var delivered=new HashMap<String,String>();
                String email=invited?HostedBetaPolicyTest.EMAIL:"fictional-student@example.test",second="second@fixture-college.edu";
                when(mail.availableFor(email)).thenReturn(true);
                doAnswer(i->{delivered.put(i.getArgument(0)+"|"+i.getArgument(1),i.getArgument(2));return null;}).when(mail).send(anyString(),anyString(),anyString());
                if(emailOnly)when(mail.availableFor(second)).thenReturn(true);
                var policy=new LocalAccountPolicy("127.0.0.1",false,"");
                HostedBetaPolicy beta=null;
                if(invited){
                    var env=HostedFullInvitePolicyTest.valid(Instant.now());
                    if(emailOnly)env.withProperty("careeros.full-invite.email-allowlisted-signup","true").withProperty("careeros.beta.invites",email+"="+HostedBetaPolicyTest.digest(HostedBetaPolicyTest.TOKEN)+","+second+"="+HostedBetaPolicyTest.digest("b3".repeat(32)));
                    beta=HostedBetaPolicy.from(env);
                    ReflectionTestUtils.setField(policy,"beta",beta);
                }
                var actions=new AccountActionsService(users,new AccountTokenStore(mongo),new AccountCredentialStore(mongo),mail,passwords,policy);
                var auth=new AuthService(users,passwords,policy,actions);
                if(invited){
                    var invitation=new HostedBetaAccountService(beta,mongo,users,passwords,actions,policy);
                    var invalid=new HostedBetaAccountService.Signup(email,"Fictional student",emailOnly?null:HostedBetaPolicyTest.TOKEN,false,"full-v1");
                    assertThrows(ResponseStatusException.class,()->invitation.signup(invalid));
                    assertEquals(0,raw.getCollection("beta_invitation_claims").countDocuments());
                    if(emailOnly){
                        invitation.signup(new HostedBetaAccountService.Signup("unknown@fixture-college.edu","Unknown",null,true,"full-v1"));
                        assertEquals(0,raw.getCollection("users").countDocuments());
                    }
                    var valid=new HostedBetaAccountService.Signup(email,"Preliminary student",emailOnly?null:HostedBetaPolicyTest.TOKEN,true,"full-v1");
                    invitation.signup(valid);
                    if(emailOnly){
                        invitation.signup(new HostedBetaAccountService.Signup(email,"Untrusted replacement",null,true,"full-v1"));
                        assertEquals("Preliminary student",users.findByEmail(email).orElseThrow().getFullName());
                        verify(mail,times(1)).send(eq(email),eq("VERIFY"),anyString());
                        invitation.signup(new HostedBetaAccountService.Signup(second,"Second participant",null,true,"full-v1"));
                        assertEquals(2,raw.getCollection("beta_invitation_claims").countDocuments());
                    }else{
                        assertThrows(ResponseStatusException.class,()->invitation.signup(valid));
                        assertEquals(1,raw.getCollection("beta_invitation_claims").countDocuments());
                    }
                }else{
                    auth.signup(SignupRequest.builder().email(email).fullName("Fictional student").password(IGNORED).build());
                }
                User pending=users.findByEmail(email).orElseThrow();
                assertNotNull(pending.getId());assertFalse(pending.getIsEmailVerified());assertEquals(0L,pending.getAuthVersion());
                assertNotNull(pending.getPassword());assertFalse(passwords.matches(IGNORED,pending.getPassword()));
                if(invited){assertEquals("full-v1",pending.getBetaPrivacyVersion());assertEquals(pending.getBetaAdultAcceptedAt(),pending.getBetaConsentAt());}
                Instant signupAt=pending.getBetaSignupAttestedAt();if(emailOnly){assertNotNull(signupAt);assertNull(pending.getBetaConsentAt());assertNull(pending.getBetaAdultAcceptedAt());}
                assertThrows(ResponseStatusException.class,()->auth.login(LoginRequest.builder().email(email).password(IGNORED).build()));
                String expired=delivered.get(email+"|VERIFY");assertNotNull(expired);
                var stored=raw.getCollection("account_tokens").find(new Document("email",email)).first();assertNotNull(stored);
                assertEquals(AuthDigests.sha256(expired),stored.getString("digest"));assertNotEquals(expired,stored.getString("digest"));
                assertEquals(1,raw.getCollection("account_tokens").updateOne(new Document("digest",AuthDigests.sha256(expired)),new Document("$set",new Document("expiresAt",Date.from(Instant.now().minusSeconds(10))))).getModifiedCount());
                if(emailOnly)assertThrows(ResponseStatusException.class,()->actions.verify(expired,PASSWORD,"Actual mailbox owner",true,"full-v1"));
                else assertThrows(ResponseStatusException.class,()->actions.verify(expired,PASSWORD));
                actions.requestVerification(email);String valid=delivered.get(email+"|VERIFY");assertNotEquals(expired,valid);
                if(emailOnly){
                    assertThrows(ResponseStatusException.class,()->actions.verify(valid,PASSWORD));
                    assertThrows(ResponseStatusException.class,()->actions.verify(valid,PASSWORD,"Actual mailbox owner",false,"full-v1"));
                    assertEquals(1,raw.getCollection("account_tokens").countDocuments(new Document("email",email)));
                    actions.verify(valid,PASSWORD,"Actual mailbox owner",true,"full-v1");
                }else actions.verify(valid,PASSWORD);
                User verified=users.findByEmail(email).orElseThrow();
                assertTrue(verified.getIsEmailVerified());assertEquals(1L,verified.getAuthVersion());assertTrue(passwords.matches(PASSWORD,verified.getPassword()));
                assertEquals(0,raw.getCollection("account_tokens").countDocuments(new Document("email",email)));
                if(emailOnly){
                    assertEquals(signupAt,verified.getBetaSignupAttestedAt());assertEquals("Actual mailbox owner",verified.getFullName());assertEquals(verified.getBetaConsentAt(),verified.getBetaAdultAcceptedAt());assertTrue(!verified.getBetaConsentAt().isBefore(signupAt));
                    assertFalse(users.findByEmail(second).orElseThrow().getIsEmailVerified());assertNull(users.findByEmail(second).orElseThrow().getBetaConsentAt());
                    assertEquals(1,raw.getCollection("account_tokens").countDocuments(new Document("email",second)));
                    assertThrows(ResponseStatusException.class,()->actions.verify(valid,PASSWORD,"Replay",true,"full-v1"));
                    OwnerTestContext.bind(verified);try{String exported=new tools.jackson.databind.ObjectMapper().writeValueAsString(new LocalPrivacyService(mongo,users,passwords,false).exportFull(email));assertTrue(exported.contains("betaSignupAttestedAt"));assertTrue(exported.contains("betaConsentAt"));assertFalse(exported.contains(second));assertFalse(exported.contains("password"));}finally{OwnerTestContext.clear();}
                }else assertThrows(ResponseStatusException.class,()->actions.verify(valid,PASSWORD));
                assertThrows(ResponseStatusException.class,()->auth.login(LoginRequest.builder().email(email).password(IGNORED).build()));
                assertTrue(auth.login(LoginRequest.builder().email(email).password(PASSWORD).build()).response().isSuccess());
                actions.requestReset(email);String reset=delivered.get(email+"|RESET");assertNotNull(reset);actions.reset(reset,NEXT);
                User resetUser=users.findByEmail(email).orElseThrow();assertEquals(2L,resetUser.getAuthVersion());assertTrue(resetUser.getIsEmailVerified());
                assertThrows(ResponseStatusException.class,()->actions.reset(reset,PASSWORD));
                assertThrows(ResponseStatusException.class,()->auth.login(LoginRequest.builder().email(email).password(PASSWORD).build()));
                assertTrue(auth.login(LoginRequest.builder().email(email).password(NEXT).build()).response().isSuccess());
                System.out.println(emailOnly?"PASS actual MongoDB approved-email nonenumeration, distinct owners, verified mailbox-controller consent, name correction, replay/expiry, reset, login and export":invited?"PASS actual MongoDB full-invite consent, passwordless signup, verification, replay/expiry, reset and login":"PASS actual MongoDB standard signup, verification, replay/expiry, reset and login");
            }
        }
    }
}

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
        assertEquals("refs/heads/validation-audit-release",System.getenv("GITHUB_REF"));
        assertEquals("anisahkausar1734/CareerOS",System.getenv("GITHUB_REPOSITORY"));
        int port=Integer.parseInt(System.getenv("CAREEROS_AUDIT_MONGO_PORT"));assertTrue(port>20000&&port<65536);
        try(var client=MongoClients.create("mongodb://127.0.0.1:"+port+"/?directConnection=true&serverSelectionTimeoutMS=3000")){
            assertTrue(client.listDatabaseNames().into(new ArrayList<>()).stream().allMatch(Set.of("admin","local","config","careeros_audit_context")::contains));
            for(boolean invited:List.of(false,true)){
                String db=invited?"careeros_audit_invited":"careeros_audit_standard";
                var mongo=new MongoTemplate(client,db);assertTrue(mongo.getCollectionNames().isEmpty());
                var raw=client.getDatabase(db);
                raw.getCollection("users").createIndex(Indexes.ascending("email"),new IndexOptions().unique(true));
                raw.getCollection("account_tokens").createIndex(Indexes.ascending("digest"),new IndexOptions().unique(true));
                var users=new MongoRepositoryFactory(mongo).getRepository(UserRepository.class);
                var passwords=new BCryptPasswordEncoder(4);var mail=mock(AccountMailDelivery.class);
                var delivered=new HashMap<String,String>();
                String email=invited?HostedBetaPolicyTest.EMAIL:"fictional-student@example.test";
                when(mail.availableFor(email)).thenReturn(true);
                doAnswer(i->{delivered.put(i.getArgument(1),i.getArgument(2));return null;}).when(mail).send(eq(email),anyString(),anyString());
                var policy=new LocalAccountPolicy("127.0.0.1",false,"");
                HostedBetaPolicy beta=null;
                if(invited){
                    beta=HostedBetaPolicy.from(HostedFullInvitePolicyTest.valid(Instant.now()));
                    ReflectionTestUtils.setField(policy,"beta",beta);
                }
                var actions=new AccountActionsService(users,new AccountTokenStore(mongo),new AccountCredentialStore(mongo),mail,passwords,policy);
                var auth=new AuthService(users,passwords,policy,actions);
                if(invited){
                    var invitation=new HostedBetaAccountService(beta,mongo,users,passwords,actions,policy);
                    var invalid=new HostedBetaAccountService.Signup(email,"Fictional student",HostedBetaPolicyTest.TOKEN,false,"full-v1");
                    assertThrows(ResponseStatusException.class,()->invitation.signup(invalid));
                    assertEquals(0,raw.getCollection("beta_invitation_claims").countDocuments());
                    var valid=new HostedBetaAccountService.Signup(email,"Fictional student",HostedBetaPolicyTest.TOKEN,true,"full-v1");
                    invitation.signup(valid);
                    assertThrows(ResponseStatusException.class,()->invitation.signup(valid));
                    assertEquals(1,raw.getCollection("beta_invitation_claims").countDocuments());
                }else{
                    auth.signup(SignupRequest.builder().email(email).fullName("Fictional student").password(IGNORED).build());
                }
                User pending=users.findByEmail(email).orElseThrow();
                assertNotNull(pending.getId());assertFalse(pending.getIsEmailVerified());assertEquals(0L,pending.getAuthVersion());
                assertNotNull(pending.getPassword());assertFalse(passwords.matches(IGNORED,pending.getPassword()));
                if(invited){assertEquals("full-v1",pending.getBetaPrivacyVersion());assertEquals(pending.getBetaAdultAcceptedAt(),pending.getBetaConsentAt());}
                assertThrows(ResponseStatusException.class,()->auth.login(LoginRequest.builder().email(email).password(IGNORED).build()));
                String expired=delivered.get("VERIFY");assertNotNull(expired);
                var stored=raw.getCollection("account_tokens").find().first();assertNotNull(stored);
                assertEquals(AuthDigests.sha256(expired),stored.getString("digest"));assertNotEquals(expired,stored.getString("digest"));
                assertEquals(1,raw.getCollection("account_tokens").updateOne(new Document("digest",AuthDigests.sha256(expired)),new Document("$set",new Document("expiresAt",Date.from(Instant.now().minusSeconds(10))))).getModifiedCount());
                assertThrows(ResponseStatusException.class,()->actions.verify(expired,PASSWORD));
                actions.requestVerification(email);String valid=delivered.get("VERIFY");assertNotEquals(expired,valid);
                actions.verify(valid,PASSWORD);
                User verified=users.findByEmail(email).orElseThrow();
                assertTrue(verified.getIsEmailVerified());assertEquals(1L,verified.getAuthVersion());assertTrue(passwords.matches(PASSWORD,verified.getPassword()));
                assertEquals(0,raw.getCollection("account_tokens").countDocuments());
                assertThrows(ResponseStatusException.class,()->actions.verify(valid,PASSWORD));
                assertThrows(ResponseStatusException.class,()->auth.login(LoginRequest.builder().email(email).password(IGNORED).build()));
                assertTrue(auth.login(LoginRequest.builder().email(email).password(PASSWORD).build()).response().isSuccess());
                actions.requestReset(email);String reset=delivered.get("RESET");assertNotNull(reset);actions.reset(reset,NEXT);
                User resetUser=users.findByEmail(email).orElseThrow();assertEquals(2L,resetUser.getAuthVersion());assertTrue(resetUser.getIsEmailVerified());
                assertThrows(ResponseStatusException.class,()->actions.reset(reset,PASSWORD));
                assertThrows(ResponseStatusException.class,()->auth.login(LoginRequest.builder().email(email).password(PASSWORD).build()));
                assertTrue(auth.login(LoginRequest.builder().email(email).password(NEXT).build()).response().isSuccess());
                System.out.println(invited?"PASS actual MongoDB full-invite consent, passwordless signup, verification, replay/expiry, reset and login":"PASS actual MongoDB standard signup, verification, replay/expiry, reset and login");
            }
        }
    }
}

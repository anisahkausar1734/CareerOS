package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.config.HostedBetaPolicyTest;
import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.*;
import com.mongodb.client.MongoClients;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.repository.support.MongoRepositoryFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Test-only, explicitly guarded ephemeral runner; never boots a hosted profile. */
@EnabledIfEnvironmentVariable(named="CAREEROS_BETA_DRILL_PHASE",matches="seed|withdraw")
class HostedBetaMongoDrillTest {
    static final String DB="careeros_hosted_beta_fixture",A="0123456789abcdef01234567",B="0123456789abcdef01234568";
    static final String EMAIL=HostedBetaPolicyTest.EMAIL,OTHER="other@fixture-college.edu",PASSWORD="fictional-only-password-01";
    @Test void realMongoOwnerWorkflow(){
        assertEquals("true",System.getenv("GITHUB_ACTIONS"));assertEquals("refs/heads/validation-beta-data",System.getenv("GITHUB_REF"));assertEquals("anisahkausar1734/CareerOS",System.getenv("GITHUB_REPOSITORY"));
        String port=System.getenv("CAREEROS_BETA_DRILL_PORT");assertNotNull(port);assertTrue(port.matches("[0-9]{5}"));assertTrue(Integer.parseInt(port)>20000&&Integer.parseInt(port)<65536);
        try(var client=MongoClients.create("mongodb://127.0.0.1:"+port+"/?directConnection=true&serverSelectionTimeoutMS=3000")){
            var mongo=new MongoTemplate(client,DB);var users=new MongoRepositoryFactory(mongo).getRepository(UserRepository.class);var passwords=new BCryptPasswordEncoder(10);
            Instant now=Instant.now();var beta=HostedBetaPolicyTest.fixture(now,Clock.systemUTC());
            var accounts=new LocalAccountPolicy("0.0.0.0",false,"");ReflectionTestUtils.setField(accounts,"beta",beta);
            var actions=mock(AccountActionsService.class);var service=new HostedBetaAccountService(beta,mongo,users,passwords,actions,accounts);
            if("seed".equals(System.getenv("CAREEROS_BETA_DRILL_PHASE"))){
                assertTrue(mongo.getCollectionNames().isEmpty(),"Expected empty disposable fixture");
                for(var pair:Map.of(A,EMAIL,B,OTHER).entrySet()){
                    String id=pair.getKey(),email=pair.getValue();
                    users.insert(User.builder().id(id).email(email).role("STUDENT").fullName("Fictional Student").password(passwords.encode(PASSWORD)).isActive(true).isEmailVerified(true).authVersion(2L).ownershipSchema(1).deletionPending(false).betaPrivacyVersion("beta-v1").betaConsentAt(now).betaAdultAcceptedAt(now).build());
                    mongo.insert(new Document("email",email).append("ownerAccountId",id).append("fullName","Beta student").append("skills",List.of(id.equals(A)?"Java":"SQL")),"student_profiles");
                    mongo.insert(new Document("email",email).append("ownerAccountId",id).append("targetRole","Backend Engineer").append("milestoneId",id.equals(A)?"fixture-a":"fixture-b"),"local_roadmap_completions");
                    mongo.insert(new Document("email",email).append("accountId",id).append("digest",AuthDigests.sha256("synthetic-token-"+id)).append("expiresAt",Date.from(now.plusSeconds(3600))),"account_tokens");
                    mongo.insert(new Document("_id",AuthDigests.sha256("beta-invite|"+email)).append("recipientHash",AuthDigests.sha256(email)).append("inviteDigest",AuthDigests.sha256("synthetic-invite-"+id)),"beta_invitation_claims");
                }
                mongo.insert(new Document("_id","fixture-mail-period").append("count",5L).append("expiresAt",Date.from(now.plusSeconds(3600))),"auth_rate_windows");
                var own=new OwnerScope.Identity(EMAIL,A,2L,false);var result=HostedBetaDataLifecycle.export(mongo,own);String json=new tools.jackson.databind.ObjectMapper().writeValueAsString(result);
                assertTrue(json.contains("fixture-a"));assertFalse(json.contains("fixture-b"));assertFalse(json.contains(OTHER));assertFalse(json.contains("password"));assertFalse(json.contains(A));
                assertThrows(ResponseStatusException.class,()->HostedBetaDataLifecycle.export(mongo,new OwnerScope.Identity(OTHER,A,2L,false)));
                assertThrows(ResponseStatusException.class,()->HostedBetaDataLifecycle.export(mongo,new OwnerScope.Identity(EMAIL,A,1L,false)));
                System.out.println("PASS actual Mongo own export, stale and cross-owner denial");
            }else{
                User user=users.findById(A).orElseThrow();assertEquals(2L,user.getAuthVersion());
                // Use the already-recorded consent time within this test-only policy window.
                var actualBeta=HostedBetaPolicyTest.fixture(user.getBetaConsentAt().plusSeconds(1),Clock.systemUTC());
                ReflectionTestUtils.setField(accounts,"beta",actualBeta);service=new HostedBetaAccountService(actualBeta,mongo,users,passwords,actions,accounts);
                OwnerTestContext.bind(user);try{service.withdraw(EMAIL,new HostedBetaAccountService.Withdrawal(PASSWORD,"WITHDRAW"));}finally{OwnerTestContext.clear();}
                User withdrawn=users.findById(A).orElseThrow();assertFalse(withdrawn.getIsActive());assertTrue(withdrawn.getDeletionPending());assertEquals(3L,withdrawn.getAuthVersion());assertFalse(accounts.permits(withdrawn));
                assertThrows(ResponseStatusException.class,()->HostedBetaDataLifecycle.export(mongo,new OwnerScope.Identity(EMAIL,A,2L,false)));
                assertTrue(users.findById(B).orElseThrow().getIsActive());
                System.out.println("PASS actual Mongo withdrawal CAS, stale export denied, second owner intact");
            }
            verifyNoInteractions(actions);
        }
    }
}

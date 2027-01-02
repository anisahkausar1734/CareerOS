package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.security.OwnerScope;
import java.time.Instant;
import java.util.*;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class HostedBetaDataLifecycleTest {
    final OwnerScope.Identity owner=new OwnerScope.Identity("fictional@example.test","owner-current",4L,false);
    final Date accepted=Date.from(Instant.parse("2026-12-28T00:00:00Z"));
    final MongoTemplate mongo=mock(MongoTemplate.class);
    Document user(){return new Document("_id",owner.accountId()).append("email",owner.email()).append("authVersion",4L).append("ownershipSchema",1).append("isActive",true).append("isEmailVerified",true).append("betaPrivacyVersion","beta-v1").append("betaAdultAcceptedAt",accepted).append("betaConsentAt",accepted).append("password","PRIVATE-PASSWORD-MARKER");}
    Document child(){return new Document("email",owner.email()).append("ownerAccountId",owner.accountId());}
    void fixture(){
        when(mongo.find(any(Query.class),eq(Document.class),anyString())).thenAnswer(call->{
            Query q=call.getArgument(0);String collection=call.getArgument(2);Document match=q.getQueryObject();
            assertEquals(owner.email(),match.get("email"));
            if(!"users".equals(collection))assertEquals(owner.accountId(),match.get("ownerAccountId"));
            return switch(collection){
                case "users" -> List.of(user());
                case "student_profiles" -> List.of(child().append("fullName","Fictional Name").append("skills",List.of("Java")).append("nextGoal","BUILD_PROJECTS").append("nextGoals",List.of("BUILD_PROJECTS","LEARN_SKILLS")).append("phoneNumber","PRIVATE-PHONE").append("studentId","PRIVATE-ID").append("collegeName","PRIVATE-COLLEGE").append("hasResume",true));
                case "local_roadmap_completions" -> List.of(child().append("targetRole","Backend Engineer").append("milestoneId","fictional-milestone"));
                default -> throw new AssertionError("Unexpected export collection: "+collection);
            };
        });
        when(mongo.exists(any(Query.class),eq("users"))).thenReturn(true);
    }
    @Test void exactThreeCollectionFieldProjectionAndOwnConsent(){
        fixture();var out=HostedBetaDataLifecycle.export(mongo,owner);String json=new tools.jackson.databind.ObjectMapper().writeValueAsString(out);
        assertTrue(json.contains("Fictional Name"));assertTrue(json.contains("BUILD_PROJECTS"));assertTrue(json.contains("LEARN_SKILLS"));assertTrue(json.contains("betaConsentAt"));assertTrue(json.contains("fictional-milestone"));
        assertFalse(json.contains("PRIVATE"));assertFalse(json.contains("owner-current"));assertFalse(json.contains("hasResume"));assertFalse(json.contains("authVersion"));
        assertEquals(Set.of("scope","users","student_profiles","local_roadmap_completions"),out.keySet());
        verify(mongo,times(3)).find(any(Query.class),eq(Document.class),anyString());verify(mongo).exists(any(Query.class),eq("users"));
    }
    @Test void neverExportsUnboundOrOtherIncarnation(){
        fixture();when(mongo.find(any(Query.class),eq(Document.class),eq("student_profiles"))).thenReturn(List.of(new Document("email",owner.email()).append("ownerAccountId","different").append("fullName","PRIVATE")));
        assertThrows(ResponseStatusException.class,()->HostedBetaDataLifecycle.export(mongo,owner));
        assertThrows(ResponseStatusException.class,()->HostedBetaDataLifecycle.export(mongo,new OwnerScope.Identity(owner.email(),owner.accountId(),4L,true)));
    }
    @Test void pendingOrRevokedAccountAndOversizeRowsFailClosed(){
        fixture();when(mongo.exists(any(Query.class),eq("users"))).thenReturn(false);assertThrows(ResponseStatusException.class,()->HostedBetaDataLifecycle.export(mongo,owner));
        when(mongo.exists(any(Query.class),eq("users"))).thenReturn(true);
        when(mongo.find(any(Query.class),eq(Document.class),eq("users"))).thenReturn(List.of(user().append("deletionPending",true)));
        assertThrows(ResponseStatusException.class,()->HostedBetaDataLifecycle.export(mongo,owner));
        when(mongo.find(any(Query.class),eq(Document.class),eq("users"))).thenReturn(List.of(user()));
        when(mongo.find(any(Query.class),eq(Document.class),eq("student_profiles"))).thenReturn(List.of(child().append("skills",Collections.nCopies(81,"SQL"))));
        assertThrows(ResponseStatusException.class,()->HostedBetaDataLifecycle.export(mongo,owner));
    }
}

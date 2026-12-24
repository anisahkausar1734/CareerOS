package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.StudentProfile;
import com.mongodb.client.result.*;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
class ResumePrivacyLifecycleTest {
    static final String A="privacy-a@example.test";
    final MongoTemplate mongo=mock(MongoTemplate.class);
    final ResumePrivacyLifecycle lifecycle=new ResumePrivacyLifecycle(mongo);
    @org.junit.jupiter.api.BeforeEach void bind(){OwnerTestContext.bind(com.careeros.careeros_backend.model.User.builder().id("privacy-a-id").email(A).isActive(true).authVersion(0L).ownershipSchema(1).build());}
    @org.junit.jupiter.api.AfterEach void clear(){OwnerTestContext.clear();}
    @Test void exactOwnedCollectionsAndLegacyRubricFilterOnly(){
        when(mongo.remove(any(Query.class),anyString())).thenReturn(DeleteResult.acknowledged(1));
        lifecycle.clearRetiredArtifacts(A);
        for(String collection:ResumePrivacyLifecycle.RETIRED)
            verify(mongo).remove(argThat(q->new Document("email",A).append("ownerAccountId","privacy-a-id").equals(q.getQueryObject())),eq(collection));
        verify(mongo).remove(argThat(q->{String json=q.getQueryObject().toJson();return json.contains(A)&&json.contains("rubricVersion")&&json.contains("resumeConsidered")&&json.contains("$ne")&&json.contains("role-coverage-v1");}),eq("skill_gap_analysis"));
        verify(mongo,never()).remove(any(Query.class),eq("local_roadmap_completions"));
        verify(mongo,never()).remove(any(Query.class),eq("applications"));
        verify(mongo,never()).remove(any(Query.class),eq("projects"));
        verify(mongo,never()).remove(any(Query.class),eq("interview_sessions"));
    }
    @Test void invalidOwnerAndUnacknowledgedCleanupFailClosed(){
        assertThrows(org.springframework.web.server.ResponseStatusException.class,()->lifecycle.clearRetiredArtifacts(""));
        verifyNoInteractions(mongo);
        when(mongo.remove(any(Query.class),eq("resume_analysis"))).thenReturn(DeleteResult.unacknowledged());
        assertThrows(IllegalStateException.class,()->lifecycle.clearRetiredArtifacts(A));
        verify(mongo,never()).remove(any(Query.class),eq("resume_refinements"));
    }
    @Test void flagsUseNarrowOwnedUpdate(){
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(StudentProfile.class))).thenReturn(UpdateResult.acknowledged(1,1L,null));
        lifecycle.syncProfileFlags(A,false);
        verify(mongo).updateFirst(argThat(q->new Document("email",A).append("ownerAccountId","privacy-a-id").equals(q.getQueryObject())),
            argThat(u->new Document("$set",new Document("hasResume",false).append("resumeAnalysisCompleted",false)).equals(u.getUpdateObject())),eq(StudentProfile.class));
    }
}

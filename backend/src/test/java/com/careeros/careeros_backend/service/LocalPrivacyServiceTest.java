package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.repository.UserRepository;
import com.mongodb.client.result.DeleteResult;
import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class LocalPrivacyServiceTest {
    final String A="fictional@example.test";
    final MongoTemplate db=mock(MongoTemplate.class);
    final UserRepository users=mock(UserRepository.class);
    final PasswordEncoder encoder=mock(PasswordEncoder.class);
    final LocalPrivacyService svc=new LocalPrivacyService(db,users,encoder,true);
    @org.junit.jupiter.api.BeforeEach void bind(){OwnerTestContext.bind(User.builder().id("a").email(A).isActive(true).authVersion(0L).build());}
    @org.junit.jupiter.api.AfterEach void clear(){OwnerTestContext.clear();}
    private Document accountRow(){return new Document("_id","a").append("email",A).append("isActive",true).append("authVersion",0L);}
    @Test void exportFiltersReturnedDocumentsEvenIfMockIgnoresProjection(){
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->Stream.of(("users".equals(i.getArgument(2))?accountRow():new Document("email",A)).append("password","SECRET").append("pdfBytes","SECRET").append("digest","SECRET").append("unknown",Map.of("email","other@example.test"))));
        var output=svc.export(A);
        assertFalse(output.toString().contains("SECRET"));
        assertFalse(output.toString().contains("other@example.test"));
        assertFalse(output.containsKey("account_tokens"));
        verify(db,times(LocalPrivacyService.FIELDS.size())).stream(argThat(q->q.getQueryObject().toJson().contains(A)),eq(Document.class),anyString());
    }
    @Test void exportIncludesOnlyOwnBoundedProfileGoal(){
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"student_profiles".equals(i.getArgument(2)))return Stream.empty();
            return Stream.of(new Document("email",A).append("nextGoal","HIGHER_STUDIES").append("conversation","SECRET"));
        });
        var result=svc.export(A).toString();
        assertTrue(result.contains("HIGHER_STUDIES"));assertFalse(result.contains("SECRET"));
    }
    @Test void exportRetainsOwnSavedListingReferenceButNoRawProviderRecord(){
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"applications".equals(i.getArgument(2))) return Stream.empty();
            return Stream.of(new Document("email",A).append("company","Fictional Corp").append("listingUrl","https://example.test/job").append("listingId","synthetic:listing").append("rawProviderPayload","SECRET"));
        });
        var output=svc.export(A).toString();
        assertTrue(output.contains("https://example.test/job"));
        assertTrue(output.contains("synthetic:listing"));
        assertFalse(output.contains("SECRET"));
    }
    @Test void mismatchedExportOwnerAndNonFixtureErasureDenied(){
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenReturn(Stream.of(new Document("email","other@example.test")));
        assertThrows(ResponseStatusException.class,()->svc.export(A));
        clearInvocations(db);
        assertThrows(ResponseStatusException.class,()->svc.erase("real@example.com","pw","DELETE MY ACCOUNT"));
        assertFalse(svc.complete("real@example.com","id"));
        verifyNoInteractions(db,users,encoder);
    }
    @Test void strictExportRejectsOldOwnerRowEvenIfDatabaseStubIgnoresQuery(){
        OwnerTestContext.bind(User.builder().id("a").email(A).isActive(true).authVersion(0L).ownershipSchema(1).build());
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow().append("ownershipSchema",1));
            if("applications".equals(i.getArgument(2)))return Stream.of(new Document("email",A).append("ownerAccountId","old-incarnation").append("notes","private old data"));
            return Stream.empty();
        });
        assertThrows(ResponseStatusException.class,()->svc.export(A));
    }
    @Test void wrongPasswordOrConfirmationDoesNotWrite(){
        when(users.findById("a")).thenReturn(Optional.of(User.builder().id("a").email(A).password("hash").isActive(true).build()));
        assertThrows(ResponseStatusException.class,()->svc.erase(A,"wrong","DELETE MY ACCOUNT"));
        assertThrows(ResponseStatusException.class,()->svc.erase(A,"wrong","DELETE"));
        verifyNoInteractions(db);
    }
    @Test void localModeOffNeverWrites(){
        var off=new LocalPrivacyService(db,users,encoder,false);
        assertThrows(ResponseStatusException.class,()->off.erase(A,"pw","DELETE MY ACCOUNT"));
        off.retryPending();
        verifyNoInteractions(db,users,encoder);
    }
    @Test void failureKeepsDisabledAccountAndRetryRemovesOnlyOwnedCollections(){
        when(users.findById("a")).thenReturn(Optional.of(User.builder().id("a").email(A).password("hash").isActive(true).authVersion(0L).build()));
        when(encoder.matches("pw","hash")).thenReturn(true);
        when(db.updateFirst(any(Query.class),any(Update.class),eq(User.class))).thenReturn(UpdateResult.acknowledged(1,1L,null));
        when(db.exists(any(Query.class),eq(User.class))).thenReturn(true);
        when(db.remove(any(Query.class),eq("resumes"))).thenThrow(new IllegalStateException("mock failure")).thenReturn(DeleteResult.acknowledged(1));
        assertFalse(svc.erase(A,"pw","DELETE MY ACCOUNT"));
        verify(db,never()).remove(any(Query.class),eq(User.class));
        verify(db).updateFirst(any(Query.class),argThat(u->Boolean.FALSE.equals(((Document)u.getUpdateObject().get("$set")).get("isActive"))&&Boolean.TRUE.equals(((Document)u.getUpdateObject().get("$set")).get("deletionPending"))),eq(User.class));
        when(db.remove(any(Query.class),eq(User.class))).thenReturn(DeleteResult.acknowledged(1));
        assertTrue(svc.complete(A,"a"));
        for(String collection:LocalPrivacyService.OWNED)verify(db,atLeastOnce()).remove(argThat(q->A.equals(q.getQueryObject().get("email"))),eq(collection));
        verify(db,never()).remove(any(Query.class),eq("jsearch_request_budget"));
        verify(db,never()).remove(any(Query.class),eq("repository_evidence"));
    }

    @Test void localModeOnRetriesPendingAccountsUnderTheSerialLock(){
        when(db.find(any(Query.class),eq(User.class))).thenAnswer(i->{
            assertTrue(com.careeros.careeros_backend.security.LocalPrivacySerialGate.LOCK.isHeldByCurrentThread());
            assertEquals(Boolean.TRUE,((Query)i.getArgument(0)).getQueryObject().get("deletionPending"));
            return List.of(User.builder().id("a").email(A).isActive(false).build());
        });
        when(db.exists(any(Query.class),eq(User.class))).thenReturn(true);
        when(db.remove(any(Query.class),eq(User.class))).thenReturn(DeleteResult.acknowledged(1));
        svc.retryPending();
        for(String collection:LocalPrivacyService.OWNED)verify(db).remove(argThat(q->A.equals(q.getQueryObject().get("email"))),eq(collection));
        verify(db).remove(any(Query.class),eq(User.class));
        assertFalse(com.careeros.careeros_backend.security.LocalPrivacySerialGate.LOCK.isHeldByCurrentThread());
    }
    @Test void residualRowsKeepMarkerAndMissingMarkerNeverDeletes(){
        when(db.exists(any(Query.class),eq(User.class))).thenReturn(true,false);
        when(db.count(any(Query.class),eq("applications"))).thenReturn(1L);
        assertFalse(svc.complete(A,"a"));
        verify(db,never()).remove(any(Query.class),eq(User.class));
        clearInvocations(db);
        assertFalse(svc.complete(A,"a"));
        verify(db,never()).remove(any(Query.class),anyString());
    }
}

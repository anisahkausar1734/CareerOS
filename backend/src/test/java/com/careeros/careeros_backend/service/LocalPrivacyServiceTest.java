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
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            String collection=i.getArgument(2);
            if(Set.of("resume_builder_drafts","interview_practice_sessions","career_guided_plans","career_progress_snapshots","career_explorer_saved","professional_records","help_feedback_logs","career_notification_state").contains(collection))return Stream.empty();
            Document row=("users".equals(collection)?accountRow():new Document("email",A).append("ownerAccountId","a")).append("password","SECRET").append("pdfBytes","SECRET").append("digest","SECRET").append("unknown",Map.of("email","other@example.test"));
            if("career_ai_conversations".equals(collection)){Date now=new Date();row.append("threads",List.of(new Document("_id",UUID.randomUUID().toString()).append("revision",1L).append("name","Fictional plan").append("createdAt",now).append("updatedAt",now).append("results",List.of()).append("rawSummary","SECRET")));}
            return Stream.of(row);
        });
        var output=svc.export(A);
        assertFalse(output.toString().contains("SECRET"));
        assertFalse(output.toString().contains("other@example.test"));
        assertFalse(output.containsKey("account_tokens"));
        assertTrue(output.toString().contains("Fictional plan"));
        verify(db).stream(argThat(q->"a".equals(q.getQueryObject().get("ownerAccountId"))),eq(Document.class),eq("career_ai_conversations"));
        verify(db,times(LocalPrivacyService.FIELDS.size())).stream(argThat(q->q.getQueryObject().toJson().contains(A)),eq(Document.class),anyString());
    }
    @Test void exportIncludesOnlyOwnResumeExtractionMetadata(){
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"resumes".equals(i.getArgument(2)))return Stream.empty();
            return Stream.of(new Document("email",A).append("resumeText","fictional sample text").append("pageCount",2)
                .append("pagesWithUsableText",1).append("resumeFileName","C:/private-path/Primary.pdf").append("pdfBytes","RAW_PRIVATE_BYTES").append("ownerAccountId","a"));
        });
        var result=svc.export(A).toString();
        assertTrue(result.contains("pageCount=2"));assertTrue(result.contains("pagesWithUsableText=1"));assertTrue(result.contains("Primary.pdf"));assertFalse(result.contains("private-path"));
        assertFalse(result.contains("RAW_PRIVATE_BYTES"));assertFalse(result.contains("ownerAccountId"));
    }
    @Test void exportIncludesAdditionalVersionMetadataAndTextButNotBytesOrOwner(){
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"resume_portfolio".equals(i.getArgument(2)))return Stream.empty();
            return Stream.of(new Document("email",A).append("ownerAccountId","a").append("recordId","fixture")
                .append("label","Practice version").append("fileName","/private-path/Version.pdf").append("resumeText","fictional text").append("pageCount",1)
                .append("pdfBytes","RAW_PRIVATE_BYTES").append("_id","internal slot"));
        });
        var output=svc.export(A).toString();
        assertTrue(output.contains("Practice version"));assertTrue(output.contains("fictional text"));assertTrue(output.contains("Version.pdf"));assertFalse(output.contains("private-path"));
        assertFalse(output.contains("RAW_PRIVATE_BYTES"));assertFalse(output.contains("internal slot"));
        assertFalse(output.contains("ownerAccountId"));assertTrue(LocalPrivacyService.OWNED.contains("resume_portfolio"));
        verify(db).stream(argThat(q->"a".equals(q.getQueryObject().get("ownerAccountId"))),eq(Document.class),eq("resume_portfolio"));
    }
    @Test void builderDraftExportUsesExactOwnerAndValidatedStructure(){
        String id=UUID.randomUUID().toString();
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"resume_builder_drafts".equals(i.getArgument(2)))return Stream.empty();
            return Stream.of(new Document("email",A).append("ownerAccountId","a").append("draftId",id).append("revision",1L)
                .append("draftJson",ResumeBuilderDraft.encode(ResumeBuilderServiceTest.draft("Private draft"))).append("unknown","NOT_EXPORTED"));
        });
        var output=svc.export(A);
        var exported=(List<?>)output.get("resume_builder_drafts");assertEquals(1,exported.size());
        var row=(Map<?,?>)exported.get(0);
        assertEquals("Private draft",((ResumeBuilderDraft.Draft)row.get("draft")).title());
        assertFalse(row.containsKey("draftJson"));assertFalse(row.containsKey("ownerAccountId"));assertFalse(row.containsKey("unknown"));
        verify(db).stream(argThat(q->"a".equals(q.getQueryObject().get("ownerAccountId"))),eq(Document.class),eq("resume_builder_drafts"));
        assertTrue(LocalPrivacyService.OWNED.contains("resume_builder_drafts"));
    }
    @Test void privatePracticeExportIsTypedExactOwnerAndDoesNotExposeHiddenSimulationResult(){
        var context=InterviewPracticeState.normalize(new InterviewPracticeState.Context(null,"Mixed",null,null,null,null,null,null,null,null));
        var bank=new InterviewPracticeBank();
        var data=InterviewPracticeState.initial(bank.version(),"SIMULATION",context,List.of("apt-pct-1"));
        data=InterviewPracticeState.apply(data,new InterviewPracticeState.Mutation(1L,"ANSWER","apt-pct-1",null,"2",null,null,null),bank);
        String json=InterviewPracticeState.encode(data),id=UUID.randomUUID().toString();
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"interview_practice_sessions".equals(i.getArgument(2)))return Stream.empty();
            return Stream.of(new Document("email",A).append("ownerAccountId","a").append("sessionId",id).append("revision",2L)
                .append("sessionJson",json).append("unknown","NOT_EXPORTED"));
        });
        var row=(Map<?,?>)((List<?>)svc.export(A).get("interview_practice_sessions")).get(0);
        var exported=(InterviewPracticeState.Data)row.get("practice");
        assertEquals("2",exported.responses().get(0).selectedOption());assertNull(exported.responses().get(0).objectiveResult());
        assertFalse(row.containsKey("sessionJson"));assertFalse(row.containsKey("ownerAccountId"));assertFalse(row.containsKey("unknown"));
        assertTrue(LocalPrivacyService.OWNED.contains("interview_practice_sessions"));
        verify(db).stream(argThat(q->"a".equals(q.getQueryObject().get("ownerAccountId"))),eq(Document.class),eq("interview_practice_sessions"));
    }
    @Test void privateAiExportProjectsOnlySavedAnswerAndNotFingerprintsOrTombstones(){
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"career_ai_copilot_results".equals(i.getArgument(2)))return Stream.empty();
            var answer=new Document("answer","Practice SQL.").append("nextSteps",List.of()).append("uncertainties",List.of()).append("unknown","SECRET");
            return Stream.of(new Document("email",A).append("ownerAccountId","a").append("resultId","fixture").append("answer",answer).append("fingerprint","PRIVATE").append("hidden",false),
                new Document("email",A).append("ownerAccountId","a").append("resultId","hidden").append("answer",answer).append("hidden",true));
        });
        var output=(List<?>)svc.export(A).get("career_ai_copilot_results");assertEquals(1,output.size());
        var safe=(Map<?,?>)output.get(0);assertEquals("Practice SQL.",((AiCopilotProtocol.Answer)safe.get("answer")).answer());
        assertFalse(safe.containsKey("fingerprint"));assertFalse(safe.containsKey("hidden"));assertFalse(safe.containsKey("ownerAccountId"));
        assertTrue(LocalPrivacyService.OWNED.contains("career_ai_copilot_results"));
        verify(db).stream(argThat(q->"a".equals(q.getQueryObject().get("ownerAccountId"))),eq(Document.class),eq("career_ai_copilot_results"));
    }
    @Test void notificationExportOnlyPreferencesAndMarkers(){
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"career_notification_state".equals(i.getArgument(2)))return Stream.empty();
            var prefs=new Document("applications",true).append("guidedPlans",true).append("credentials",false).append("interview",true).append("progress",true).append("leadDays",3).append("timeZone","Asia/Kolkata");
            var marker=new Document("eventKey","a".repeat(64)).append("read",true).append("archived",false).append("deleted",false).append("expiresOn","2027-01-01").append("secret","PRIVATE");
            return Stream.of(new Document("email",A).append("ownerAccountId","a").append("preferences",prefs).append("markers",List.of(marker)).append("revision",1L));
        });
        String json=new tools.jackson.databind.ObjectMapper().writeValueAsString(svc.export(A).get("career_notification_state"));
        assertTrue(json.contains("Asia/Kolkata"));assertFalse(json.contains("PRIVATE"));assertFalse(json.contains("ownerAccountId"));assertFalse(json.contains("revision"));
        verify(db).stream(argThat(q->"a".equals(q.getQueryObject().get("ownerAccountId"))),eq(Document.class),eq("career_notification_state"));
        assertTrue(LocalPrivacyService.OWNED.contains("career_notification_state"));
    }
    @Test void helpFeedbackExportOwnerOnlyAndNoDeletedTombstones(){
        String id="a1234567-1234-4234-8234-123456789abc";
        var entry=HelpFeedbackData.newEntry(new HelpFeedbackData.CreateRequest(0L,id,"BUG","HOME","Fictional issue","Fictional details","","","",null,null,"",true),"2026-12-28T00:00:00Z");
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"help_feedback_logs".equals(i.getArgument(2)))return Stream.empty();
            return Stream.of(new Document("email",A).append("ownerAccountId","a").append("entriesJson",HelpFeedbackData.encode(List.of(entry))).append("ignored","SECRET"),new Document("email",A).append("ownerAccountId","a").append("entriesJson","[]"));
        });
        Object exported=svc.export(A).get("help_feedback_logs");assertEquals(1,((List<?>)exported).size());String json=new tools.jackson.databind.ObjectMapper().writeValueAsString(exported);
        assertTrue(json.contains("Fictional issue"));assertFalse(json.contains("SECRET"));assertFalse(json.contains("ownerAccountId"));assertFalse(json.contains("entriesJson"));
        verify(db).stream(argThat(q->"a".equals(q.getQueryObject().get("ownerAccountId"))),eq(Document.class),eq("help_feedback_logs"));assertTrue(LocalPrivacyService.OWNED.contains("help_feedback_logs"));
    }
    @Test void professionalRecordsExportOwnerOnlyAndNoTombstones(){
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"professional_records".equals(i.getArgument(2)))return Stream.empty();
            var entry=new Document("_id","a1234567-1234-4234-8234-123456789abc").append("title","Fictional certificate").append("type","CERTIFICATE").append("credentialId","private fixture ID").append("skills",List.of("SQL")).append("unknown","SECRET");
            return Stream.of(new Document("email",A).append("ownerAccountId","a").append("entries",List.of(entry)).append("revision",1L),
                new Document("email",A).append("ownerAccountId","a").append("entries",List.of()).append("revision",2L));
        });
        Object exported=svc.export(A).get("professional_records");assertEquals(1,((List<?>)exported).size());
        String json=new tools.jackson.databind.ObjectMapper().writeValueAsString(exported);
        assertTrue(json.contains("private fixture ID"));assertTrue(json.contains("Fictional certificate"));assertFalse(json.contains("SECRET"));assertFalse(json.contains("ownerAccountId"));assertFalse(json.contains("revision"));
        verify(db).stream(argThat(q->"a".equals(q.getQueryObject().get("ownerAccountId"))),eq(Document.class),eq("professional_records"));
        assertTrue(LocalPrivacyService.OWNED.contains("professional_records"));
    }
    @Test void savedExplorerExportPrivateKnownFieldsAndNoDeletedTombstone(){
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"career_explorer_saved".equals(i.getArgument(2)))return Stream.empty();
            var entry=new Document("roleId","civil-structural").append("status","EXPLORING").append("activityTried",true).append("reflection","My fictional bridge note").append("unknown","SECRET");
            return Stream.of(new Document("email",A).append("ownerAccountId","a").append("entries",List.of(entry)).append("preferences",List.of("design-physical")).append("revision",1L),
                new Document("email",A).append("ownerAccountId","a").append("entries",List.of()).append("preferences",List.of()).append("revision",2L));
        });
        Object exported=svc.export(A).get("career_explorer_saved");assertEquals(1,((List<?>)exported).size());
        String json=new tools.jackson.databind.ObjectMapper().writeValueAsString(exported);
        assertTrue(json.contains("My fictional bridge note"));assertTrue(json.contains("design-physical"));assertFalse(json.contains("SECRET"));assertFalse(json.contains("ownerAccountId"));assertFalse(json.contains("revision"));
        verify(db).stream(argThat(q->"a".equals(q.getQueryObject().get("ownerAccountId"))),eq(Document.class),eq("career_explorer_saved"));
    }
    @Test void progressSnapshotExportOnlyOwnObservedAggregate(){
        String id=UUID.randomUUID().toString(),json=CareerProgressMetrics.encode(LocalProgressObservationServiceTest.observed("GENERAL",2));
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"career_progress_snapshots".equals(i.getArgument(2)))return Stream.empty();
            return Stream.of(new Document("email",A).append("ownerAccountId","a").append("snapshots",List.of(new Document("_id",id).append("revision",1L).append("observationJson",json).append("rawResume","PRIVATE_TEXT"))));
        });
        String exported=new tools.jackson.databind.ObjectMapper().writeValueAsString(svc.export(A).get("career_progress_snapshots"));
        assertTrue(exported.contains("recordedSkills"));assertTrue(exported.contains("career-progress-v1"));assertFalse(exported.contains("PRIVATE_TEXT"));assertFalse(exported.contains("observationJson"));assertFalse(exported.contains("ownerAccountId"));
        verify(db).stream(argThat(q->"a".equals(q.getQueryObject().get("ownerAccountId"))),eq(Document.class),eq("career_progress_snapshots"));
    }
    @Test void guidedPlanExportIsExactOwnerAndExcludesInternalContextStamp(){
        String id=UUID.randomUUID().toString();Date now=new Date();String json=GuidedPlanData.encode(GuidedPlanServiceTest.plan("COMPLETED"));
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"career_guided_plans".equals(i.getArgument(2)))return Stream.empty();
            return Stream.of(new Document("email",A).append("ownerAccountId","a").append("plans",List.of(new Document("_id",id).append("revision",2L).append("planJson",json).append("createdAt",now).append("updatedAt",now).append("contextStamp","PRIVATE_STAMP").append("rawQuestion","PRIVATE_QUESTION"))));
        });
        var output=svc.export(A);String encoded=new tools.jackson.databind.ObjectMapper().writeValueAsString(output.get("career_guided_plans"));
        assertTrue(encoded.contains("COMPLETED"));assertTrue(encoded.contains("My career plan"));assertFalse(encoded.contains("PRIVATE_STAMP"));assertFalse(encoded.contains("PRIVATE_QUESTION"));assertFalse(encoded.contains("planJson"));assertFalse(encoded.contains("ownerAccountId"));
        verify(db).stream(argThat(q->"a".equals(q.getQueryObject().get("ownerAccountId"))),eq(Document.class),eq("career_guided_plans"));
    }
    @Test void exportIncludesOnlyOwnBoundedProfileGoals(){
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"student_profiles".equals(i.getArgument(2)))return Stream.empty();
            return Stream.of(new Document("email",A).append("nextGoal","HIGHER_STUDIES").append("nextGoals",List.of("HIGHER_STUDIES","LEARN_SKILLS")).append("conversation","SECRET"));
        });
        var result=svc.export(A).toString();
        assertTrue(result.contains("HIGHER_STUDIES"));assertTrue(result.contains("LEARN_SKILLS"));assertFalse(result.contains("SECRET"));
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
    @Test void exportIncludesProjectFactsAndSavedEvidenceButNoRawProviderData(){
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"projects".equals(i.getArgument(2)))return Stream.empty();
            return Stream.of(new Document("email",A).append("projectName","Fictional project")
                .append("individualContribution","Implemented validation").append("achievements","Synthetic test")
                .append("completedImprovements",List.of("tests")).append("reviewedRepositoryUrl","https://github.com/fakeowner/fakerepo")
                .append("publicReviewedAt","2026-12-24T00:00:00Z").append("publicObserved",List.of("Documentation")).append("publicManifestStatus","CHECKED_SELECTED").append("publicDependencySignals",List.of("Spring Boot test starter — pom.xml")).append("publicSourceStatus","CHECKED_SAMPLE").append("publicSourceIndicators",List.of("JAVA_WEB_HANDLER"))
                .append("rawProviderPayload","SECRET"));
        });
        var output=svc.export(A).toString();
        assertTrue(output.contains("Implemented validation"));assertTrue(output.contains("completedImprovements=[tests]"));
        assertTrue(output.contains("publicObserved=[Documentation]"));assertTrue(output.contains("Spring Boot test starter — pom.xml"));assertTrue(output.contains("JAVA_WEB_HANDLER"));assertTrue(output.contains("https://github.com/fakeowner/fakerepo"));
        assertFalse(output.contains("SECRET"));assertTrue(LocalPrivacyService.OWNED.contains("projects"));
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
    @Test void exportIncludesOnlyFixedReadmeAggregateAndNoBody(){
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"projects".equals(i.getArgument(2)))return Stream.empty();
            return Stream.of(new Document("email",A).append("publicArchiveCoverage",new Document("commitSha","a".repeat(40)).append("readmeStatus","CHECKED").append("readmeSignals",List.of("PURPOSE","SETUP")).append("readmeSections",2).append("rawReadme","SECRET_FIXTURE")));
        });
        var output=svc.export(A).toString();assertTrue(output.contains("readmeSignals=[PURPOSE, SETUP]"));assertTrue(output.contains("readmeStatus=CHECKED"));assertFalse(output.contains("SECRET_FIXTURE"));assertFalse(output.contains("rawReadme"));
    }
    @Test void exportScopeContainsOnlyBoundedAggregateCounts(){
        when(db.stream(any(Query.class),eq(Document.class),anyString())).thenAnswer(i->{
            if("users".equals(i.getArgument(2)))return Stream.of(accountRow());
            if(!"projects".equals(i.getArgument(2)))return Stream.empty();
            var scope=new Document("totalRegularFiles",22).append("candidateSourceFiles",12).append("inspectedUniqueFiles",7)
                .append("skippedDuplicate",1).append("skippedCap",-1).append("skippedOversize",1.5)
                .append("skippedUnavailable",999999).append("rawPath","SECRET_FIXTURE");
            return Stream.of(new Document("email",A).append("publicArchiveCoverage",new Document("scopeCoverage",scope)));
        });
        var result=svc.export(A).toString();assertTrue(result.contains("totalRegularFiles=22"));assertTrue(result.contains("inspectedUniqueFiles=7"));
        assertTrue(result.contains("skippedDuplicate=1"));assertFalse(result.contains("skippedCap"));assertFalse(result.contains("skippedOversize"));assertFalse(result.contains("skippedUnavailable"));
        assertFalse(result.contains("SECRET_FIXTURE"));assertFalse(result.contains("rawPath"));
    }
}

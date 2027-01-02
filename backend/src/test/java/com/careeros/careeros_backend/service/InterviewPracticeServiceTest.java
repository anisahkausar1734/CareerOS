package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.*;
import org.junit.jupiter.api.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Update;
import org.bson.Document;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static com.careeros.careeros_backend.service.InterviewPracticeState.*;
class InterviewPracticeServiceTest {
    final MongoTemplate mongo=mock(MongoTemplate.class);
    final UserRepository users=mock(UserRepository.class);
    final InterviewPracticeBank bank=new InterviewPracticeBank();
    final String EMAIL="fixture@example.test";
    final User owner=User.builder().id("owner").email(EMAIL).isActive(true).authVersion(0L).ownershipSchema(1).build();
    final ResumeRepository resumes=mock(ResumeRepository.class);
    final ResumePortfolioService portfolio=mock(ResumePortfolioService.class);
    final InterviewPracticeService service=new InterviewPracticeService(mongo,users,bank,mock(ApplicationService.class),mock(LocalPortfolioService.class),resumes,portfolio);
    @BeforeEach void bind(){OwnerTestContext.bind(owner);when(users.findById("owner")).thenReturn(Optional.of(owner));}
    @AfterEach void clear(){OwnerTestContext.clear();}
    StartRequest start(String id){return new StartRequest(id,"GUIDED",bank.version(),InterviewPracticeStateTest.context(),List.of("be-b1"));}
    @Test void fixedSlotsCapDurableInsertsAndDoNotUpsert(){
        when(mongo.findOne(any(Query.class),eq(InterviewPracticeRecord.class))).thenReturn(null);
        when(mongo.insert(any(InterviewPracticeRecord.class))).thenThrow(new DuplicateKeyException("synthetic slot"));
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.start(EMAIL,start(UUID.randomUUID().toString()))).getStatusCode().value());
        verify(mongo,times(12)).insert(argThat((InterviewPracticeRecord row)->row.getId().startsWith("practice:owner:")&&EMAIL.equals(row.getEmail())&&"owner".equals(row.getOwnerAccountId())));
    }
    @Test void ownResumeReferenceRequiresExactStoredLocalTimestampEvenWithEquivalentFormatting(){
        var stamp=java.time.LocalDateTime.of(2026,12,1,12,0);
        when(resumes.findByEmailAndOwnerAccountId(EMAIL,"owner")).thenReturn(Optional.of(Resume.builder().id("fixture").email(EMAIL).ownerAccountId("owner").uploadedAt(stamp).pdfBytes(new byte[]{1,2,3}).build()));
        when(mongo.findOne(any(Query.class),eq(InterviewPracticeRecord.class))).thenReturn(null);
        when(mongo.insert(any(InterviewPracticeRecord.class))).thenAnswer(i->i.getArgument(0));
        Context exact=new Context(null,"Mixed",null,null,null,null,null,"PRIMARY",null,"2026-12-01T12:00:00.000");
        assertEquals(stamp.toString(),service.start(EMAIL,new StartRequest(UUID.randomUUID().toString(),"GUIDED",bank.version(),exact,List.of("be-b1"))).context().resumeUploadedAt());
        Context changed=new Context(null,"Mixed",null,null,null,null,null,"PRIMARY",null,"2026-12-01T12:00:00.001");
        assertThrows(ResponseStatusException.class,()->service.start(EMAIL,new StartRequest(UUID.randomUUID().toString(),"GUIDED",bank.version(),changed,List.of("be-b1"))));
        String id=UUID.randomUUID().toString();var fractional=stamp.plusNanos(120_000_000);
        when(portfolio.list(EMAIL)).thenReturn(List.of(new ResumePortfolioService.Metadata(id,"Fictional",fractional,1,1,true)));
        Context additional=new Context(null,"Mixed",null,null,null,null,null,"PORTFOLIO",id,"2026-12-01T12:00:00.1200");
        assertEquals(fractional.toString(),service.start(EMAIL,new StartRequest(UUID.randomUUID().toString(),"GUIDED",bank.version(),additional,List.of("be-b1"))).context().resumeUploadedAt());
    }
    @Test void historyIncludesOnlyNoteCountAndOwnedDetailIncludesTheNote(){
        String id=UUID.randomUUID().toString();
        Data d=initial(bank.version(),"GUIDED",InterviewPracticeStateTest.context(),List.of("be-b1"));
        d=apply(d,InterviewPracticeStateTest.mutation("NOTE","be-b1",null,null,null,null,"Fictional revision detail"),bank);
        d=apply(d,InterviewPracticeStateTest.mutation("COMPLETE",null,null,null,null,null,null),bank);
        Instant now=Instant.now();
        var row=InterviewPracticeRecord.builder().id("practice:owner:1").email(EMAIL).ownerAccountId("owner").sessionId(id).revision(3L)
            .createdAt(now).updatedAt(now).completedAt(now).sessionJson(encode(d)).build();
        when(mongo.find(any(Query.class),eq(InterviewPracticeRecord.class))).thenReturn(List.of(row));
        when(mongo.findOne(any(Query.class),eq(InterviewPracticeRecord.class))).thenReturn(row);
        var history=service.list(EMAIL).get(0);
        assertEquals(1,history.summary().savedNoteCount());
        String json=new tools.jackson.databind.ObjectMapper().writeValueAsString(history);
        assertTrue(json.contains("savedNoteCount"));
        assertFalse(json.contains("Fictional revision detail"));
        assertEquals("Fictional revision detail",service.get(EMAIL,id).responses().get(0).note());
    }
    @Test void skipPersistsNavigationAndFinalCompletionInSingleOwnerRevisionUpdate(){
        String id=UUID.randomUUID().toString();Instant now=Instant.now();
        Data data=initial(bank.version(),"GUIDED",InterviewPracticeStateTest.context(),List.of("be-b1","apt-pct-1"));
        var row=InterviewPracticeRecord.builder().id("practice:owner:1").email(EMAIL).ownerAccountId("owner").sessionId(id).revision(1L)
            .createdAt(now).updatedAt(now).sessionJson(encode(data)).build();
        when(mongo.findOne(any(Query.class),eq(InterviewPracticeRecord.class))).thenReturn(row);
        when(mongo.findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(InterviewPracticeRecord.class))).thenAnswer(i->{
            Query query=i.getArgument(0);Update update=i.getArgument(1);Document filter=query.getQueryObject(),set=(Document)update.getUpdateObject().get("$set");
            assertEquals(EMAIL,filter.getString("email"));assertEquals("owner",filter.getString("ownerAccountId"));
            assertEquals(row.getId(),filter.getString("_id"));assertEquals(id,filter.getString("sessionId"));assertEquals(row.getRevision(),filter.getLong("revision"));
            assertEquals(row.getRevision()+1L,set.getLong("revision"));
            row.setRevision(set.getLong("revision"));row.setSessionJson(set.getString("sessionJson"));row.setUpdatedAt((Instant)set.get("updatedAt"));
            if(set.containsKey("completedAt"))row.setCompletedAt((Instant)set.get("completedAt"));
            return row;
        });
        var result=service.change(EMAIL,id,new Mutation(1L,"SKIP","be-b1",null,null,null,null,null));
        assertEquals(2L,result.revision());assertEquals(1,result.currentIndex());assertEquals("IN_PROGRESS",result.status());assertNull(result.completedAt());assertEquals("SKIPPED",result.responses().get(0).state());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.change(EMAIL,id,new Mutation(1L,"SKIP","be-b1",null,null,null,null,null))).getStatusCode().value());
        var finalResult=service.change(EMAIL,id,new Mutation(2L,"SKIP","apt-pct-1",null,null,null,null,null));
        assertEquals("COMPLETED",finalResult.status());assertNotNull(finalResult.completedAt());assertFalse(finalResult.canContinue());
        assertEquals(3L,finalResult.revision());assertEquals(2,finalResult.summary().skipped());assertEquals(0,finalResult.summary().unanswered());
        verify(mongo,times(2)).findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(InterviewPracticeRecord.class));
        assertEquals(finalResult,service.get(EMAIL,id));
    }
    @Test void idempotentSameOperationReturnsSavedStateButDifferentPayloadRejected(){
        String id=UUID.randomUUID().toString();
        Data data=initial(bank.version(),"GUIDED",InterviewPracticeStateTest.context(),List.of("be-b1"));
        var row=InterviewPracticeRecord.builder().id("practice:owner:1").email(EMAIL).ownerAccountId("owner").sessionId(id).revision(1L).createdAt(Instant.now()).updatedAt(Instant.now()).sessionJson(encode(data)).build();
        when(mongo.findOne(any(Query.class),eq(InterviewPracticeRecord.class))).thenReturn(row);
        assertEquals(id,service.start(EMAIL,start(id)).id());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.start(EMAIL,new StartRequest(id,"SIMULATION",bank.version(),InterviewPracticeStateTest.context(),List.of("be-b1")))).getStatusCode().value());
        verify(mongo,never()).insert(any(InterviewPracticeRecord.class));
    }
}

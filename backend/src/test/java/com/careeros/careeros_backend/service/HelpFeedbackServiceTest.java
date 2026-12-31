package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.UserRepository;
import java.util.*;
import org.bson.Document;
import org.junit.jupiter.api.*;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.web.server.ResponseStatusException;
import static com.careeros.careeros_backend.service.HelpFeedbackData.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class HelpFeedbackServiceTest {
    static final String EMAIL="fictional@example.test", ID="a1234567-1234-4234-8234-123456789abc";
    final User owner=User.builder().id("owner").email(EMAIL).isActive(true).authVersion(0L).ownershipSchema(1).build();
    final CentralAiPolicy policy=mock(CentralAiPolicy.class);
    final MongoTemplate mongo=mock(MongoTemplate.class);
    final UserRepository users=mock(UserRepository.class);
    final HelpFeedbackService svc=new HelpFeedbackService(policy,mongo,users);
    HelpFeedbackRecord stored;
    @BeforeEach void bind(){
        OwnerTestContext.bind(owner);when(policy.localRelease()).thenReturn(true);when(policy.privateWorkspaceRelease(anyString())).thenCallRealMethod();when(users.findById("owner")).thenReturn(Optional.of(owner));
        when(mongo.findOne(any(Query.class),eq(HelpFeedbackRecord.class))).thenAnswer(i->{var q=i.<Query>getArgument(0).getQueryObject();return scoped(q)?stored:null;});
        when(mongo.insert(any(HelpFeedbackRecord.class))).thenAnswer(i->{if(stored!=null)throw new org.springframework.dao.DuplicateKeyException("fixture");stored=i.getArgument(0);return stored;});
        when(mongo.findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(HelpFeedbackRecord.class))).thenAnswer(i->{
            var q=i.<Query>getArgument(0).getQueryObject();if(!scoped(q)||!stored.getRevision().equals(q.get("revision")))return null;
            Document set=(Document)i.<Update>getArgument(1).getUpdateObject().get("$set");
            stored=HelpFeedbackRecord.builder().id(stored.getId()).email(stored.getEmail()).ownerAccountId(stored.getOwnerAccountId()).revision((Long)set.get("revision")).entriesJson((String)set.get("entriesJson")).build();return stored;});
    }
    boolean scoped(Document q){return stored!=null&&stored.getId().equals(q.get("_id"))&&stored.getEmail().equals(q.get("email"))&&stored.getOwnerAccountId().equals(q.get("ownerAccountId"));}
    @AfterEach void clear(){OwnerTestContext.clear();}
    CreateRequest sample(long revision,String id,String title,boolean metadata){return new CreateRequest(revision,id,"BUG","RESUME_CENTER",title," Fictional note\r\nLine two ","Steps","Expected","Actual","ONCE",3,"Reason",metadata);}
    @Test void explicitOwnerRevisionRetryAndDeletionFence(){
        assertEquals(new View(0,List.of()),svc.get(EMAIL));
        var request=sample(0,ID,"  Fictional issue ",true);
        var a=svc.create(EMAIL,request);assertEquals(1,a.revision());var e=a.entries().get(0);assertEquals("Fictional issue",e.title());assertEquals("Fictional note\nLine two",e.description());assertEquals(new Metadata("RESUME_CENTER","help-log-v1"),e.technicalMetadata());assertEquals("OPEN",e.status());assertEquals(e.createdAt(),e.updatedAt());
        assertEquals(a,svc.create(EMAIL,request));assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.create(EMAIL,sample(0,ID,"Changed",true))).getStatusCode().value());
        var b=svc.edit(EMAIL,ID,new EditRequest(1L,true,"Follow-up"));assertEquals(2,b.revision());assertEquals("CLOSED",b.entries().get(0).status());assertEquals("Follow-up",b.entries().get(0).followUps().get(0).text());
        assertEquals(b,svc.create(EMAIL,request));assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.edit(EMAIL,ID,new EditRequest(1L,false,null))).getStatusCode().value());
        assertEquals(new View(3,List.of()),svc.delete(EMAIL,ID,2L));assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.create(EMAIL,request)).getStatusCode().value());
    }
    @Test void separateAccountAndClosedHosted(){
        svc.create(EMAIL,sample(0,ID,"Fixture",false));assertNull(svc.get(EMAIL).entries().get(0).technicalMetadata());
        OwnerTestContext.clear();var replacement=User.builder().id("replacement").email(EMAIL).isActive(true).authVersion(0L).ownershipSchema(1).build();OwnerTestContext.bind(replacement);
        when(users.findById("replacement")).thenReturn(Optional.of(replacement));assertEquals(new View(0,List.of()),svc.get(EMAIL));assertEquals(404,assertThrows(ResponseStatusException.class,()->svc.delete(EMAIL,ID,0L)).getStatusCode().value());assertEquals("owner",stored.getOwnerAccountId());
        when(policy.hosted()).thenReturn(true);assertEquals(503,assertThrows(ResponseStatusException.class,()->svc.get(EMAIL)).getStatusCode().value());
    }
    @Test void strictFieldsBoundsAndMetadataNoCoercion(){
        var mapper=new tools.jackson.databind.ObjectMapper();
        for(String json:List.of("{\"expectedRevision\":0,\"operationId\":\"x\",\"category\":\"BUG\",\"feature\":\"GENERAL\",\"title\":\"x\",\"description\":\"x\",\"technicalMetadata\":{\"raw\":\"x\"}}","{\"expectedRevision\":\"0\",\"followUp\":\"x\"}","{\"expectedRevision\":0,\"followUp\":\"x\",\"operator\":true}"))
            assertThrows(ResponseStatusException.class,()->validateRequest(mapper.readTree(json),json.contains("operationId")));
        assertThrows(ResponseStatusException.class,()->svc.create(EMAIL,sample(0,ID,"x".repeat(151),false)));
        assertThrows(ResponseStatusException.class,()->svc.create(EMAIL,sample(0,ID,"x\u202e",false)));
        assertThrows(ResponseStatusException.class,()->svc.create(EMAIL,sample(0,"not-uuid","x",true)));
        assertNull(stored);
    }
    @Test void boundedFollowUpsAndExplicitExport(){
        var view=svc.create(EMAIL,sample(0,ID,"Fixture",true));
        for(int i=0;i<5;i++)view=svc.edit(EMAIL,ID,new EditRequest(view.revision(),null,"Note "+i));
        assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.edit(EMAIL,ID,new EditRequest(6L,null,"One too many"))).getStatusCode().value());
        assertEquals(5,view.entries().get(0).followUps().size());
        assertEquals(view.entries(),decode(stored.getEntriesJson()));assertTrue(LocalPrivacyService.OWNED.contains("help_feedback_logs"));assertFalse(new tools.jackson.databind.ObjectMapper().writeValueAsString(view).contains("ownerAccountId"));assertFalse(view.toString().contains("Fictional note"));
    }

    @Test void fullInvitePrivateWorkspaceStillRequiresExactCurrentOwnerAndActiveInvite(){
        when(policy.hosted()).thenReturn(true);
        when(policy.fullInviteFor(EMAIL)).thenReturn(true);
        assertDoesNotThrow(()->svc.get(EMAIL));
        assertEquals(401,assertThrows(ResponseStatusException.class,()->svc.get(EMAIL+"-other")).getStatusCode().value());
        when(policy.fullInviteFor(EMAIL)).thenReturn(false);
        assertEquals(503,assertThrows(ResponseStatusException.class,()->svc.get(EMAIL)).getStatusCode().value());
    }
}

package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import org.junit.jupiter.api.*;
import org.bson.Document;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AiThreadServiceTest {
    final String email="fixture@example.test";
    final User owner=User.builder().id("owner").email(email).isActive(true).authVersion(0L).ownershipSchema(1).build();
    final CentralAiPolicy policy=mock(CentralAiPolicy.class);
    final MongoTemplate mongo=mock(MongoTemplate.class);
    final UserRepository users=mock(UserRepository.class);
    final AiThreadService svc=new AiThreadService(policy,mongo,users);
    AiThreadRecord state;
    final Map<String,AiCopilotRecord> answers=new HashMap<>();
    @BeforeEach void bind(){
        OwnerTestContext.bind(owner);when(policy.localRelease()).thenReturn(true);when(users.findById("owner")).thenReturn(Optional.of(owner));
        when(mongo.findOne(any(Query.class),eq(AiThreadRecord.class))).thenAnswer(i->{
            var q=i.<Query>getArgument(0).getQueryObject();return state!=null&&state.getEmail().equals(q.get("email"))&&state.getOwnerAccountId().equals(q.get("ownerAccountId"))&&state.getId().equals(q.get("_id"))?state:null;});
        when(mongo.insert(any(AiThreadRecord.class))).thenAnswer(i->{if(state!=null)throw new org.springframework.dao.DuplicateKeyException("fixture");state=i.getArgument(0);return state;});
        when(mongo.findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(AiThreadRecord.class))).thenAnswer(i->{
            var q=i.<Query>getArgument(0).getQueryObject();if(state==null||!state.getOwnerAccountId().equals(q.get("ownerAccountId"))||!state.getRevision().equals(q.get("revision")))return null;
            Document set=(Document)i.<Update>getArgument(1).getUpdateObject().get("$set");
            state=AiThreadRecord.builder().id(state.getId()).email(state.getEmail()).ownerAccountId(state.getOwnerAccountId()).revision((Long)set.get("revision")).threads((List<AiThreadService.View>)set.get("threads")).build();return state;});
        when(mongo.findOne(any(Query.class),eq(AiCopilotRecord.class))).thenAnswer(i->{var q=i.<Query>getArgument(0).getQueryObject();return answers.get(q.get("resultId"));});
    }
    @AfterEach void clear(){OwnerTestContext.clear();}
    AiThreadService.Ref answer(int slot,String text){
        String rid=UUID.randomUUID().toString();Instant now=Instant.now();
        var a=AiCopilotRecord.builder().id("ai-copilot:owner:"+slot).email(email).ownerAccountId("owner").resultId(rid).revision(2L).status("SUCCEEDED").fingerprint("a".repeat(64)).operations(List.of(UUID.randomUUID().toString())).model(CentralAiPolicy.MODEL).promptVersion("copilot-safe-v1").language("ENGLISH").createdAt(now).updatedAt(now).lastAttemptAt(now).generatedAt(now).hidden(false).answer(new AiCopilotProtocol.Answer(text,List.of(),List.of())).build();
        answers.put(rid,a);return new AiThreadService.Ref(rid,2L);
    }
    @Test void boundedIdempotentCreateOrderedEditAndDeleteNoCopiedResult(){
        var a=answer(1,"Learn SQL.");var b=answer(2,"Practice joins.");String op=UUID.randomUUID().toString();
        var request=new AiThreadService.CreateRequest(op,"Career plan",List.of(a,b));var first=svc.create(email,request);assertEquals(first,svc.create(email,request));
        assertEquals(List.of(a,b),first.results());assertEquals(1,first.revision());assertEquals(1,svc.list(email).size());
        var edited=svc.edit(email,op,new AiThreadService.EditRequest(1L,"Follow-up",List.of(b,a)));assertEquals(2,edited.revision());assertEquals(List.of(b,a),edited.results());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.edit(email,op,new AiThreadService.EditRequest(1L,"Old",List.of()))).getStatusCode().value());
        svc.delete(email,op,2L);assertTrue(svc.list(email).isEmpty());assertEquals(2,answers.size());verify(mongo,never()).remove(any(Query.class),eq(AiCopilotRecord.class));
    }
    @Test void selectedOrderedContextOnlyCurrentOwnResultsAndNoTitleOrIds(){
        var a=answer(1,"First recommendation.");var b=answer(2,"Second recommendation.");
        var t=svc.create(email,new AiThreadService.CreateRequest(UUID.randomUUID().toString(),"PRIVATE THREAD TITLE",List.of(a,b)));
        var input=AiCopilotProtocol.input(new AiCopilotProtocol.PreviewRequest(UUID.randomUUID().toString(),"What next?","ENGLISH",false,false,"COPILOT",false,null,null,null,null,null,null,t.id(),1L,"Continue the plan"));
        var context=svc.context(OwnerScope.require(email),t.id(),1L,input.threadSummary());
        var prompt=AiCopilotProtocol.prompt("owner",CentralAiPolicy.MODEL,input,null,Map.of(),context);
        assertEquals("copilot-safe-v4",input.version());assertTrue(prompt.userPayload().indexOf("First recommendation.")<prompt.userPayload().indexOf("Second recommendation."));
        assertFalse(prompt.userPayload().contains("PRIVATE THREAD TITLE"));assertFalse(prompt.userPayload().contains(a.resultId()));assertFalse(prompt.userPayload().contains(t.id()));
        answers.get(a.resultId()).setRevision(3L);
        assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.context(OwnerScope.require(email),t.id(),1L,input.threadSummary())).getStatusCode().value());
        assertEquals(List.of(a,b),svc.list(email).get(0).results()); // stale references not silently replaced
        OwnerTestContext.clear();OwnerTestContext.bind(User.builder().id("other").email("other@example.test").isActive(true).authVersion(0L).ownershipSchema(1).build());
        assertTrue(svc.list("other@example.test").isEmpty());assertEquals(404,assertThrows(ResponseStatusException.class,()->svc.context(OwnerScope.require("other@example.test"),t.id(),1L,"Continue")).getStatusCode().value());
    }
    @Test void strictBoundsNoRawFieldsAndHostedOff(){
        var a=answer(1,"Learn.");assertThrows(ResponseStatusException.class,()->svc.create(email,new AiThreadService.CreateRequest(UUID.randomUUID().toString(),"My plan",List.of(a,a))));
        assertThrows(ResponseStatusException.class,()->svc.create(email,new AiThreadService.CreateRequest(UUID.randomUUID().toString(),"me@example.test",List.of())));
        for(int i=0;i<5;i++)svc.create(email,new AiThreadService.CreateRequest(UUID.randomUUID().toString(),"Plan "+i,List.of()));
        assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.create(email,new AiThreadService.CreateRequest(UUID.randomUUID().toString(),"Sixth",List.of()))).getStatusCode().value());
        var node=new tools.jackson.databind.ObjectMapper().readTree("{\"operationId\":\"x\",\"name\":\"plan\",\"results\":[{\"resultId\":\"x\",\"revision\":\"1\"}]}");
        assertThrows(ResponseStatusException.class,()->AiThreadService.validateRequest(node,true));when(policy.hosted()).thenReturn(true);assertEquals(503,assertThrows(ResponseStatusException.class,()->svc.list(email)).getStatusCode().value());
    }
    @Test void exportOnlyApprovedNestedFields(){
        String id=UUID.randomUUID().toString(),result=UUID.randomUUID().toString();Date now=new Date();
        var raw=new Document("id",id).append("revision",1L).append("name","Plan").append("createdAt",now).append("updatedAt",now).append("results",List.of(new Document("resultId",result).append("revision",2L).append("answer","PRIVATE"))).append("summary","SECRET");
        var safe=AiThreadService.exportThreads(List.of(raw));assertFalse(safe.toString().contains("SECRET"));assertFalse(safe.toString().contains("PRIVATE"));assertEquals("Plan",safe.get(0).get("name"));assertTrue(LocalPrivacyService.OWNED.contains("career_ai_conversations"));
    }
    @Test void actualMongoMappingAndExportRoundTrip(){
        var conversions=org.springframework.data.mongodb.core.convert.MongoCustomConversions.create(adapter->{});
        var context=new org.springframework.data.mongodb.core.mapping.MongoMappingContext();
        context.setSimpleTypeHolder(conversions.getSimpleTypeHolder());context.afterPropertiesSet();
        var converter=new org.springframework.data.mongodb.core.convert.MappingMongoConverter(org.springframework.data.mongodb.core.convert.NoOpDbRefResolver.INSTANCE,context);
        converter.setCustomConversions(conversions);converter.afterPropertiesSet();
        var ref=answer(1,"Example recommendation.");
        var thread=svc.create(email,new AiThreadService.CreateRequest(UUID.randomUUID().toString(),"Plan",List.of(ref)));
        Document raw=new Document();converter.write(state,raw);
        var restored=converter.read(AiThreadRecord.class,raw);assertEquals(List.of(thread),restored.getThreads());
        var exported=AiThreadService.exportThreads(raw.get("threads"));assertEquals(thread.id(),exported.get(0).get("id"));assertEquals(List.of(ref),exported.get(0).get("results"));assertFalse(exported.toString().contains("Example recommendation"));
    }
}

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

class LocalProgressObservationServiceTest {
    final String EMAIL="fixture@example.test";
    final User owner=User.builder().id("owner").email(EMAIL).isActive(true).authVersion(0L).ownershipSchema(1).build();
    final CentralAiPolicy policy=mock(CentralAiPolicy.class);
    final CareerProgressMetrics metrics=mock(CareerProgressMetrics.class);
    final MongoTemplate mongo=mock(MongoTemplate.class);
    final UserRepository users=mock(UserRepository.class);
    final LocalProgressObservationService svc=new LocalProgressObservationService(policy,metrics,mongo,users);
    CareerProgressSnapshotRecord state;
    static CareerProgressMetrics.Observation observed(String purpose,Integer skills){
        var c=new CareerProgressMetrics.Context("Third year","EXPLORING",null,"EXPLORE_CAREERS",purpose,null);
        Map<String,Integer> values=new LinkedHashMap<>();CareerProgressMetrics.KEYS.forEach(k->values.put(k,null));values.put("recordedSkills",skills);
        return new CareerProgressMetrics.Observation("2026-12-28T10:00:00Z",CareerProgressMetrics.VERSION,c,values,CareerProgressMetrics.compareKey(c),null);
    }
    @BeforeEach void bind(){
        OwnerTestContext.bind(owner);when(policy.localRelease()).thenReturn(true);when(policy.privateWorkspaceRelease(anyString())).thenCallRealMethod();when(users.findById("owner")).thenReturn(Optional.of(owner));when(metrics.current(any(),anyString())).thenAnswer(i->observed(i.getArgument(1),2));
        when(mongo.findOne(any(Query.class),eq(CareerProgressSnapshotRecord.class))).thenAnswer(i->{var q=i.<Query>getArgument(0).getQueryObject();return state!=null&&state.getEmail().equals(q.get("email"))&&state.getOwnerAccountId().equals(q.get("ownerAccountId"))&&state.getId().equals(q.get("_id"))?state:null;});
        when(mongo.insert(any(CareerProgressSnapshotRecord.class))).thenAnswer(i->{if(state!=null)throw new org.springframework.dao.DuplicateKeyException("fixture");state=i.getArgument(0);return state;});
        when(mongo.findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(CareerProgressSnapshotRecord.class))).thenAnswer(i->{
            var q=i.<Query>getArgument(0).getQueryObject();if(state==null||!state.getOwnerAccountId().equals(q.get("ownerAccountId"))||!state.getRevision().equals(q.get("revision")))return null;
            Document set=(Document)i.<Update>getArgument(1).getUpdateObject().get("$set");
            state=CareerProgressSnapshotRecord.builder().id(state.getId()).email(state.getEmail()).ownerAccountId(state.getOwnerAccountId()).revision((Long)set.get("revision")).snapshots((List<CareerProgressSnapshotRecord.Saved>)set.get("snapshots")).build();return state;});
    }
    @AfterEach void clear(){OwnerTestContext.clear();}
    @Test void readOnlyCurrentAndIdempotentExplicitCaptureNeverRewritesHistory(){
        assertEquals(2,svc.current(EMAIL,"GENERAL").metrics().get("recordedSkills"));assertNull(state);assertTrue(svc.list(EMAIL).isEmpty());
        String operation=UUID.randomUUID().toString();var request=new LocalProgressObservationService.CreateRequest(operation,"GENERAL");
        var first=svc.create(EMAIL,request);String id=first.id();assertNotEquals(operation,id);assertEquals("2026-12-28T10:00:00Z",first.observation().observedAt());
        when(metrics.current(any(),eq("GENERAL"))).thenReturn(observed("GENERAL",4));
        assertEquals(first,svc.create(EMAIL,request));assertEquals(2,svc.list(EMAIL).get(0).observation().metrics().get("recordedSkills"));
        assertEquals(4,svc.current(EMAIL,"GENERAL").metrics().get("recordedSkills"));
        assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.delete(EMAIL,id,2L)).getStatusCode().value());
        svc.delete(EMAIL,id,1L);assertTrue(svc.list(EMAIL).isEmpty());
        var later=svc.create(EMAIL,request);assertNotEquals(id,later.id());assertEquals(404,assertThrows(ResponseStatusException.class,()->svc.delete(EMAIL,id,1L)).getStatusCode().value());
    }
    @Test void boundedOwnerScopedAndHostedClosed(){
        var one=svc.create(EMAIL,new LocalProgressObservationService.CreateRequest(UUID.randomUUID().toString(),"GENERAL"));
        for(int i=1;i<12;i++)svc.create(EMAIL,new LocalProgressObservationService.CreateRequest(UUID.randomUUID().toString(),"GENERAL"));
        assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.create(EMAIL,new LocalProgressObservationService.CreateRequest(UUID.randomUUID().toString(),"GENERAL"))).getStatusCode().value());
        OwnerTestContext.clear();var other=User.builder().id("other").email("other@example.test").isActive(true).authVersion(0L).ownershipSchema(1).build();OwnerTestContext.bind(other);when(users.findById("other")).thenReturn(Optional.of(other));
        assertTrue(svc.list(other.getEmail()).isEmpty());assertEquals(404,assertThrows(ResponseStatusException.class,()->svc.delete(other.getEmail(),one.id(),1L)).getStatusCode().value());
        when(policy.hosted()).thenReturn(true);assertEquals(503,assertThrows(ResponseStatusException.class,()->svc.current(other.getEmail(),"GENERAL")).getStatusCode().value());
    }
    @Test void mappingExportRoundTripAndClientCannotSupplyObservation(){
        var converters=org.springframework.data.mongodb.core.convert.MongoCustomConversions.create(adapter->{});
        var mapping=new org.springframework.data.mongodb.core.mapping.MongoMappingContext();mapping.setSimpleTypeHolder(converters.getSimpleTypeHolder());mapping.afterPropertiesSet();
        var converter=new org.springframework.data.mongodb.core.convert.MappingMongoConverter(org.springframework.data.mongodb.core.convert.NoOpDbRefResolver.INSTANCE,mapping);converter.setCustomConversions(converters);converter.afterPropertiesSet();
        var created=svc.create(EMAIL,new LocalProgressObservationService.CreateRequest(UUID.randomUUID().toString(),"GENERAL"));
        Document raw=new Document();converter.write(state,raw);var restored=converter.read(CareerProgressSnapshotRecord.class,raw);assertEquals(state.getSnapshots(),restored.getSnapshots());
        var exported=LocalProgressObservationService.exportSnapshots(raw.get("snapshots"));assertEquals(created.observation(),exported.get(0).get("observation"));assertFalse(exported.get(0).containsKey("observationJson"));assertFalse(exported.get(0).containsKey("operationId"));assertTrue(LocalPrivacyService.OWNED.contains("career_progress_snapshots"));
        var node=new tools.jackson.databind.ObjectMapper().readTree("{\"operationId\":\"fixture\",\"purpose\":\"GENERAL\",\"observedAt\":\"1990-01-01T00:00:00Z\"}");
        assertThrows(ResponseStatusException.class,()->LocalProgressObservationService.validateRequest(node));
        when(metrics.current(any(),eq("GENERAL"))).thenReturn(observed("GENERAL",null));assertEquals(503,assertThrows(ResponseStatusException.class,()->svc.create(EMAIL,new LocalProgressObservationService.CreateRequest(UUID.randomUUID().toString(),"GENERAL"))).getStatusCode().value());
    }

    @Test void fullInvitePrivateWorkspaceStillRequiresExactCurrentOwnerAndActiveInvite(){
        when(policy.hosted()).thenReturn(true);
        when(policy.fullInviteFor(EMAIL)).thenReturn(true);
        assertDoesNotThrow(()->svc.current(EMAIL,"GENERAL"));
        assertEquals(401,assertThrows(ResponseStatusException.class,()->svc.current(EMAIL+"-other","GENERAL")).getStatusCode().value());
        when(policy.fullInviteFor(EMAIL)).thenReturn(false);
        assertEquals(503,assertThrows(ResponseStatusException.class,()->svc.current(EMAIL,"GENERAL")).getStatusCode().value());
    }
}

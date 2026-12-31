package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.UserRepository;
import org.junit.jupiter.api.*;
import org.bson.Document;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static com.careeros.careeros_backend.service.CareerExplorerData.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class CareerExplorerSavedServiceTest {
    final String EMAIL="fixture@example.test";
    final User owner=User.builder().id("owner").email(EMAIL).isActive(true).authVersion(0L).ownershipSchema(1).build();
    final CentralAiPolicy policy=mock(CentralAiPolicy.class);
    final MongoTemplate mongo=mock(MongoTemplate.class);
    final UserRepository users=mock(UserRepository.class);
    final CareerExplorerSavedService svc=new CareerExplorerSavedService(policy,mongo,users);
    CareerExplorerSavedRecord state;
    @BeforeEach void bind(){
        OwnerTestContext.bind(owner);when(policy.localRelease()).thenReturn(true);when(policy.privateWorkspaceRelease(anyString())).thenCallRealMethod();when(users.findById("owner")).thenReturn(Optional.of(owner));
        when(mongo.findOne(any(Query.class),eq(CareerExplorerSavedRecord.class))).thenAnswer(i->{var q=i.<Query>getArgument(0).getQueryObject();return state!=null&&state.getId().equals(q.get("_id"))&&state.getEmail().equals(q.get("email"))&&state.getOwnerAccountId().equals(q.get("ownerAccountId"))?state:null;});
        when(mongo.insert(any(CareerExplorerSavedRecord.class))).thenAnswer(i->{if(state!=null)throw new org.springframework.dao.DuplicateKeyException("fixture");state=i.getArgument(0);return state;});
        when(mongo.findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(CareerExplorerSavedRecord.class))).thenAnswer(i->{
            var q=i.<Query>getArgument(0).getQueryObject();if(state==null||!state.getId().equals(q.get("_id"))||!state.getEmail().equals(q.get("email"))||!state.getOwnerAccountId().equals(q.get("ownerAccountId"))||!state.getRevision().equals(q.get("revision")))return null;
            Document set=(Document)i.<Update>getArgument(1).getUpdateObject().get("$set");
            state=CareerExplorerSavedRecord.builder().id(state.getId()).email(state.getEmail()).ownerAccountId(state.getOwnerAccountId()).revision((Long)set.get("revision")).entries((List<Entry>)set.get("entries")).preferences((List<String>)set.get("preferences")).build();return state;});
    }
    @AfterEach void clear(){OwnerTestContext.clear();}
    static Entry entry(String status){return new Entry("mechanical-design",status,true,"Tried a fictional design exercise.");}
    @Test void exactRevisionAndDeleteFenceNeverResetOrRestoreOldPrivateNotes(){
        assertEquals(new View(0,List.of(),List.of()),svc.get(EMAIL));assertNull(state);
        assertEquals(0,svc.delete(EMAIL,0L).revision());assertNull(state);
        var request=new SaveRequest(0L,List.of(new Entry("mechanical-design","EXPLORING",true,"  Fictional note\r\nSecond line  ")),List.of("design-physical"));
        var first=svc.save(EMAIL,request);assertEquals(1,first.revision());assertEquals("Fictional note\nSecond line",first.entries().get(0).reflection());
        assertEquals(first,svc.save(EMAIL,new SaveRequest(1L,first.entries(),first.preferences())));
        assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.save(EMAIL,request)).getStatusCode().value());
        var second=svc.save(EMAIL,new SaveRequest(1L,List.of(entry("SHORTLISTED")),List.of("design-physical","investigate-research")));assertEquals(2,second.revision());
        var cleared=svc.delete(EMAIL,2L);assertEquals(3,cleared.revision());assertTrue(cleared.entries().isEmpty());assertTrue(cleared.preferences().isEmpty());assertTrue(state.getEntries().isEmpty());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.save(EMAIL,new SaveRequest(2L,second.entries(),second.preferences()))).getStatusCode().value());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.save(EMAIL,request)).getStatusCode().value());
        var recreated=svc.save(EMAIL,new SaveRequest(3L,List.of(entry("ALTERNATIVE")),List.of()));assertEquals(4,recreated.revision());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.delete(EMAIL,2L)).getStatusCode().value());
        verify(mongo,never()).remove(any(Query.class),eq(CareerExplorerSavedRecord.class));
    }
    @Test void differentIncarnationWithSameEmailCannotReadOrOverwriteAndHostedClosed(){
        svc.save(EMAIL,new SaveRequest(0L,List.of(entry("INTERESTED")),List.of()));
        OwnerTestContext.clear();var replacement=User.builder().id("replacement").email(EMAIL).isActive(true).authVersion(0L).ownershipSchema(1).build();OwnerTestContext.bind(replacement);when(users.findById("replacement")).thenReturn(Optional.of(replacement));
        assertEquals(0,svc.get(EMAIL).revision());assertTrue(svc.get(EMAIL).entries().isEmpty());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.save(EMAIL,new SaveRequest(1L,List.of(),List.of()))).getStatusCode().value());
        assertEquals("owner",state.getOwnerAccountId());assertEquals(1,state.getRevision());
        when(policy.hosted()).thenReturn(true);assertEquals(503,assertThrows(ResponseStatusException.class,()->svc.get(EMAIL)).getStatusCode().value());
    }
    @Test void strictCatalogAndNestedShapeNoCurrentOrArbitraryData(){
        assertEquals(32,ROLES.size());assertEquals(9,PREFERENCES.size());assertTrue(ROLES.contains("bioinformatics"));
        for(Entry bad:List.of(new Entry("unknown-role","INTERESTED",false,""),new Entry("software-engineer","CURRENT",false,""),new Entry("software-engineer","EXPLORING",null,""),new Entry("software-engineer","EXPLORING",false,"x".repeat(401)),new Entry("software-engineer","EXPLORING",false,"\u202eunsafe"))){
            assertThrows(ResponseStatusException.class,()->svc.save(EMAIL,new SaveRequest(0L,List.of(bad),List.of())));
        }
        assertThrows(ResponseStatusException.class,()->entries(List.of(entry("INTERESTED"),entry("EXPLORING"))));
        assertThrows(ResponseStatusException.class,()->entries(ROLES.stream().limit(21).map(id->new Entry(id,"INTERESTED",false,"")).toList()));
        assertThrows(ResponseStatusException.class,()->preferences(List.of("unknown")));assertThrows(ResponseStatusException.class,()->preferences(List.of("build-software","build-software")));
        var mapper=new tools.jackson.databind.ObjectMapper();
        var node=mapper.readTree("{\"expectedRevision\":0,\"entries\":[{\"roleId\":\"software-engineer\",\"status\":\"EXPLORING\",\"activityTried\":\"false\",\"reflection\":\"\"}],\"preferences\":[]}");
        assertThrows(ResponseStatusException.class,()->validateRequest(node));
        var hidden=mapper.readTree("{\"expectedRevision\":0,\"entries\":[{\"roleId\":\"software-engineer\",\"status\":\"EXPLORING\",\"activityTried\":false,\"reflection\":\"\",\"interest\":\"anything\"}],\"preferences\":[]}");
        assertThrows(ResponseStatusException.class,()->validateRequest(hidden));assertNull(state);
    }
    @Test void mongoRoundTripAndPrivateExportOnlyKnownFields(){
        var conversions=org.springframework.data.mongodb.core.convert.MongoCustomConversions.create(adapter->{});
        var mapping=new org.springframework.data.mongodb.core.mapping.MongoMappingContext();mapping.setSimpleTypeHolder(conversions.getSimpleTypeHolder());mapping.afterPropertiesSet();
        var converter=new org.springframework.data.mongodb.core.convert.MappingMongoConverter(org.springframework.data.mongodb.core.convert.NoOpDbRefResolver.INSTANCE,mapping);converter.setCustomConversions(conversions);converter.afterPropertiesSet();
        var view=svc.save(EMAIL,new SaveRequest(0L,List.of(entry("NOT_PURSUING")),List.of("design-physical")));
        Document raw=new Document();converter.write(state,raw);var restored=converter.read(CareerExplorerSavedRecord.class,raw);
        assertEquals(view.entries(),restored.getEntries());assertEquals(view.preferences(),restored.getPreferences());
        assertEquals(view.entries(),exportEntries(raw.get("entries")));assertEquals(view.preferences(),exportPreferences(raw.get("preferences")));
        assertTrue(LocalPrivacyService.OWNED.contains("career_explorer_saved"));assertFalse(new tools.jackson.databind.ObjectMapper().writeValueAsString(view).contains("ownerAccountId"));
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

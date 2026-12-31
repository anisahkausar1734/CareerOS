package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.UserRepository;
import org.junit.jupiter.api.*;
import org.bson.Document;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static com.careeros.careeros_backend.service.ProfessionalRecordsData.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ProfessionalRecordsServiceTest {
    final String EMAIL="fixture@example.test",ID="a1234567-1234-4234-8234-123456789abc";
    final User owner=User.builder().id("owner").email(EMAIL).isActive(true).authVersion(0L).ownershipSchema(1).build();
    final CentralAiPolicy policy=mock(CentralAiPolicy.class);
    final MongoTemplate mongo=mock(MongoTemplate.class);
    final UserRepository users=mock(UserRepository.class);
    final ProfessionalRecordsService svc=new ProfessionalRecordsService(policy,mongo,users);
    ProfessionalRecordsRecord state;
    @BeforeEach void bind(){
        OwnerTestContext.bind(owner);when(policy.localRelease()).thenReturn(true);when(policy.privateWorkspaceRelease(anyString())).thenCallRealMethod();when(users.findById("owner")).thenReturn(Optional.of(owner));
        when(mongo.findOne(any(Query.class),eq(ProfessionalRecordsRecord.class))).thenAnswer(i->{var q=i.<Query>getArgument(0).getQueryObject();return state!=null&&state.getId().equals(q.get("_id"))&&state.getEmail().equals(q.get("email"))&&state.getOwnerAccountId().equals(q.get("ownerAccountId"))?state:null;});
        when(mongo.insert(any(ProfessionalRecordsRecord.class))).thenAnswer(i->{if(state!=null)throw new org.springframework.dao.DuplicateKeyException("fixture");state=i.getArgument(0);return state;});
        when(mongo.findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(ProfessionalRecordsRecord.class))).thenAnswer(i->{
            var q=i.<Query>getArgument(0).getQueryObject();if(state==null||!state.getId().equals(q.get("_id"))||!state.getEmail().equals(q.get("email"))||!state.getOwnerAccountId().equals(q.get("ownerAccountId"))||!state.getRevision().equals(q.get("revision")))return null;
            Document set=(Document)i.<Update>getArgument(1).getUpdateObject().get("$set");
            state=ProfessionalRecordsRecord.builder().id(state.getId()).email(state.getEmail()).ownerAccountId(state.getOwnerAccountId()).revision((Long)set.get("revision")).entries((List<Entry>)set.get("entries")).build();return state;});
    }
    @AfterEach void clear(){OwnerTestContext.clear();}
    Entry sample(String issue,String expiry,String url,List<String> skills){return new Entry(ID,"  Fictional award  ","AWARD"," Fictional issuer ",issue,expiry," private ID ",url,skills," Note\r\nSecond line ");}
    @Test void exactRevisionAndDeletionFence(){
        assertEquals(new View(0,List.of()),svc.get(EMAIL));
        var input=new SaveRequest(0L,List.of(sample("2025-01-01","2026-01-01","https://example.test/credential",List.of("SQL"))));
        var first=svc.save(EMAIL,input);assertEquals(1,first.revision());assertEquals("Fictional award",first.entries().get(0).title());assertEquals("Note\nSecond line",first.entries().get(0).description());
        assertEquals(first,svc.save(EMAIL,new SaveRequest(1L,first.entries())));
        assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.save(EMAIL,input)).getStatusCode().value());
        var deleted=svc.delete(EMAIL,1L);assertEquals(new View(2,List.of()),deleted);
        assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.save(EMAIL,new SaveRequest(1L,first.entries()))).getStatusCode().value());
        assertEquals(3,svc.save(EMAIL,new SaveRequest(2L,first.entries())).revision());
        verify(mongo,never()).remove(any(Query.class),eq(ProfessionalRecordsRecord.class));
    }
    @Test void separateOwnerAndHostedDisabled(){
        svc.save(EMAIL,new SaveRequest(0L,List.of(sample(null,null,null,null))));
        OwnerTestContext.clear();var replacement=User.builder().id("replacement").email(EMAIL).isActive(true).authVersion(0L).ownershipSchema(1).build();OwnerTestContext.bind(replacement);
        when(users.findById("replacement")).thenReturn(Optional.of(replacement));assertEquals(0,svc.get(EMAIL).revision());assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.delete(EMAIL,1L)).getStatusCode().value());
        assertEquals("owner",state.getOwnerAccountId());
        when(policy.hosted()).thenReturn(true);assertEquals(503,assertThrows(ResponseStatusException.class,()->svc.get(EMAIL)).getStatusCode().value());
    }
    @Test void strictDatesUrlsLimitsAndFields(){
        for(Entry bad:List.of(sample("2025-02-30",null,null,null),sample("2026-01-01","2025-12-31",null,null),sample(null,null,"http://example.test",null),sample(null,null,"https://name:secret@example.test",null),sample(null,null,"https://127.0.0.1/a",null),sample(null,null,null,List.of("SQL","sql")),sample(null,null,null,List.of("SQL\u202e"))))
            assertThrows(ResponseStatusException.class,()->svc.save(EMAIL,new SaveRequest(0L,List.of(bad))));
        Entry v=sample(null,null,null,null);assertThrows(ResponseStatusException.class,()->entries(List.of(v,v)));assertThrows(ResponseStatusException.class,()->entries(Collections.nCopies(21,v)));
        var mapper=new tools.jackson.databind.ObjectMapper();assertThrows(ResponseStatusException.class,()->validateRequest(mapper.readTree("{\"expectedRevision\":0,\"entries\":[{\"id\":\"x\",\"title\":3,\"type\":\"CERTIFICATE\"}]}")));
        assertThrows(ResponseStatusException.class,()->validateRequest(mapper.readTree("{\"expectedRevision\":0,\"entries\":[{\"id\":\"x\",\"title\":\"x\",\"type\":\"CERTIFICATE\",\"verified\":true}]}")));
        assertNull(state);
    }
    @Test void actualMongoMappingAndExplicitExport(){
        var conversions=org.springframework.data.mongodb.core.convert.MongoCustomConversions.create(adapter->{});
        var mapping=new org.springframework.data.mongodb.core.mapping.MongoMappingContext();mapping.setSimpleTypeHolder(conversions.getSimpleTypeHolder());mapping.afterPropertiesSet();
        var converter=new org.springframework.data.mongodb.core.convert.MappingMongoConverter(org.springframework.data.mongodb.core.convert.NoOpDbRefResolver.INSTANCE,mapping);converter.setCustomConversions(conversions);converter.afterPropertiesSet();
        var view=svc.save(EMAIL,new SaveRequest(0L,List.of(sample(null,null,"https://example.test/credential",List.of("SQL")))));
        Document raw=new Document();converter.write(state,raw);assertEquals(view.entries(),converter.read(ProfessionalRecordsRecord.class,raw).getEntries());assertEquals(view.entries(),exportEntries(raw.get("entries")));
        assertTrue(LocalPrivacyService.OWNED.contains("professional_records"));assertFalse(new tools.jackson.databind.ObjectMapper().writeValueAsString(view).contains("ownerAccountId"));assertFalse(view.toString().contains("private ID"));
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

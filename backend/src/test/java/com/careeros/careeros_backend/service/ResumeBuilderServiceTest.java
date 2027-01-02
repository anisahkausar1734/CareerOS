package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.UserRepository;
import com.mongodb.client.result.DeleteResult;
import java.time.Instant;
import java.util.*;
import org.bson.Document;
import org.junit.jupiter.api.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ResumeBuilderServiceTest {
    final MongoTemplate db=mock(MongoTemplate.class);
    final UserRepository users=mock(UserRepository.class);
    final ResumeBuilderService service=new ResumeBuilderService(db,users);
    final User a=owner("owner-a","a@example.test"),b=owner("owner-b","b@example.test");
    final Map<String,ResumeBuilderDraftRecord> rows=new HashMap<>();
    static User owner(String id,String email){return User.builder().id(id).email(email).isActive(true).ownershipSchema(1).authVersion(0L).build();}
    static ResumeBuilderDraft.Draft draft(String title){
        return new ResumeBuilderDraft.Draft(title,"CLASSIC_ACADEMIC","INDUSTRY_INTERNSHIP","Backend Engineer",
            new ResumeBuilderDraft.Contact("Fictional Student","student@example.test","+91 99999 99999","Example City","Student",
                List.of(new ResumeBuilderDraft.Link("Portfolio","https://example.test/portfolio"))),
            "Actual synthetic coursework",List.of(new ResumeBuilderDraft.Section("section-1","PROJECTS","Projects",true,
                List.of(new ResumeBuilderDraft.Entry("entry-1","Synthetic project","Coursework","2026","",List.of("Implemented a fictional task"))))));
    }
    static boolean matches(ResumeBuilderDraftRecord row,Document q){
        return row.getId().equals(q.get("_id"))&&row.getEmail().equals(q.get("email"))&&row.getOwnerAccountId().equals(q.get("ownerAccountId"))
            &&(!q.containsKey("draftId")||row.getDraftId().equals(q.get("draftId")))
            &&(!q.containsKey("revision")||row.getRevision().equals(q.get("revision")));
    }
    @BeforeEach void setup(){
        OwnerTestContext.bind(a);
        when(users.findById(a.getId())).thenReturn(Optional.of(a));when(users.findById(b.getId())).thenReturn(Optional.of(b));
        when(db.findOne(any(Query.class),eq(ResumeBuilderDraftRecord.class))).thenAnswer(i->{
            Document q=i.<Query>getArgument(0).getQueryObject();return rows.values().stream().filter(r->matches(r,q)).findFirst().orElse(null);
        });
        when(db.insert(any(ResumeBuilderDraftRecord.class))).thenAnswer(i->{
            ResumeBuilderDraftRecord row=i.getArgument(0);if(rows.putIfAbsent(row.getId(),row)!=null)throw new DuplicateKeyException("fixture slot");return row;
        });
        when(db.findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(ResumeBuilderDraftRecord.class))).thenAnswer(i->{
            Document q=i.<Query>getArgument(0).getQueryObject(),u=i.<Update>getArgument(1).getUpdateObject();
            var row=rows.values().stream().filter(r->matches(r,q)).findFirst().orElse(null);
            if(row==null)return null;
            Document set=(Document)u.get("$set");row.setDraftJson((String)set.get("draftJson"));row.setUpdatedAt((Instant)set.get("updatedAt"));row.setRevision(row.getRevision()+1);return row;
        });
        when(db.remove(any(Query.class),eq(ResumeBuilderDraftRecord.class))).thenAnswer(i->{
            Document q=i.<Query>getArgument(0).getQueryObject();int old=rows.size();rows.entrySet().removeIf(e->matches(e.getValue(),q));return DeleteResult.acknowledged(old-rows.size());
        });
    }
    @AfterEach void clear(){OwnerTestContext.clear();}
    @Test void saveReloadRevisionConflictAndDeleteRecreateAba(){
        var empty=service.get(a.getEmail());assertEquals(0,empty.revision());assertNull(empty.draft());assertNull(empty.draftId());
        var first=service.save(a.getEmail(),new ResumeBuilderDraft.SaveRequest(null,0L,draft("First")));
        assertEquals(1,first.revision());assertNotNull(first.draftId());assertEquals(draft("First"),service.get(a.getEmail()).draft());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.save(a.getEmail(),new ResumeBuilderDraft.SaveRequest(null,0L,draft("Duplicate create")))).getStatusCode().value());
        var second=service.save(a.getEmail(),new ResumeBuilderDraft.SaveRequest(first.draftId(),1L,draft("Second")));
        assertEquals(2,second.revision());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.save(a.getEmail(),new ResumeBuilderDraft.SaveRequest(first.draftId(),1L,draft("Stale")))).getStatusCode().value());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.delete(a.getEmail(),first.draftId(),1L)).getStatusCode().value());
        service.delete(a.getEmail(),second.draftId(),2L);assertNull(service.get(a.getEmail()).draft());
        var recreated=service.save(a.getEmail(),new ResumeBuilderDraft.SaveRequest(null,0L,draft("New")));
        assertNotEquals(first.draftId(),recreated.draftId());assertEquals(1,recreated.revision());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.save(a.getEmail(),new ResumeBuilderDraft.SaveRequest(first.draftId(),1L,draft("Old incarnation")))).getStatusCode().value());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.delete(a.getEmail(),first.draftId(),1L)).getStatusCode().value());
        assertEquals("New",service.get(a.getEmail()).draft().title());
    }
    @Test void accountScopeAndFreshIncarnation(){
        var first=service.save(a.getEmail(),new ResumeBuilderDraft.SaveRequest(null,0L,draft("A private")));
        OwnerTestContext.bind(b);assertNull(service.get(b.getEmail()).draft());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.save(b.getEmail(),new ResumeBuilderDraft.SaveRequest(first.draftId(),1L,draft("Foreign")))).getStatusCode().value());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.delete(b.getEmail(),first.draftId(),1L)).getStatusCode().value());
        var own=service.save(b.getEmail(),new ResumeBuilderDraft.SaveRequest(null,0L,draft("B private")));assertNotEquals(first.draftId(),own.draftId());
        User successor=owner("new-owner",a.getEmail());OwnerTestContext.bind(successor);
        when(users.findById(successor.getId())).thenReturn(Optional.of(successor));
        assertNull(service.get(a.getEmail()).draft());
        assertThrows(ResponseStatusException.class,()->service.delete(a.getEmail(),first.draftId(),1L));
        OwnerTestContext.bind(a);when(users.findById(a.getId())).thenReturn(Optional.empty());
        assertEquals(401,assertThrows(ResponseStatusException.class,()->service.save(a.getEmail(),new ResumeBuilderDraft.SaveRequest(first.draftId(),1L,draft("Stale owner")))).getStatusCode().value());
        assertEquals(2,rows.size());
    }
    @Test void strictNestedSchemaAndLimits(){
        var valid=draft("Valid");assertEquals(valid,ResumeBuilderDraft.decode(ResumeBuilderDraft.encode(valid)));
        String raw=ResumeBuilderDraft.encode(valid);
        var mapper=JsonMapper.builder().build();
        ResumeBuilderDraft.validateRequestShape(mapper.readTree("{\"draftId\":null,\"revision\":0,\"draft\":"+raw+"}"));
        assertThrows(ResponseStatusException.class,()->ResumeBuilderDraft.validateRequestShape(mapper.readTree("{\"draftId\":null,\"revision\":\"0\",\"draft\":"+raw+"}")));
        assertThrows(ResponseStatusException.class,()->ResumeBuilderDraft.validateRequestShape(mapper.readTree("{\"draftId\":null,\"revision\":0,\"draft\":"+raw.replace("\"hidden\":true","\"hidden\":\"true\"")+"}")));
        assertThrows(ResponseStatusException.class,()->ResumeBuilderDraft.validateRequestShape(mapper.readTree("{\"draftId\":null,\"revision\":0,\"draft\":"+raw.substring(0,raw.length()-1)+",\"jobDescription\":\"not stored\"}}")));
        assertThrows(ResponseStatusException.class,()->ResumeBuilderDraft.decode(raw.substring(0,raw.length()-1)+",\"unexpected\":\"private\"}"));
        assertThrows(ResponseStatusException.class,()->ResumeBuilderDraft.encode(draft("x".repeat(81))));
        assertThrows(ResponseStatusException.class,()->ResumeBuilderDraft.encode(draft("::")));
        String legacy=raw.replace("+91 99999 99999","0000000000");
        var corrected=ResumeBuilderDraft.decode(legacy);
        assertEquals("0000000000",corrected.contact().phone());
        assertThrows(ResponseStatusException.class,()->ResumeBuilderDraft.encode(corrected));
        var badContact=new ResumeBuilderDraft.Contact("","not-an-email","","","",List.of());
        assertThrows(ResponseStatusException.class,()->ResumeBuilderDraft.encode(new ResumeBuilderDraft.Draft("","MODERN","GENERAL","",badContact,"",List.of())));
        var duplicate=new ResumeBuilderDraft.Draft("","MODERN","GENERAL","",valid.contact(),"",List.of(valid.sections().get(0),valid.sections().get(0)));
        assertThrows(ResponseStatusException.class,()->ResumeBuilderDraft.encode(duplicate));
        var bullets=Collections.nCopies(8,"x".repeat(500));var entries=new ArrayList<ResumeBuilderDraft.Entry>();
        for(int i=0;i<7;i++)entries.add(new ResumeBuilderDraft.Entry("entry-"+i,"","","","",bullets));
        var huge=new ResumeBuilderDraft.Draft("","MODERN","GENERAL","",valid.contact(),"",List.of(new ResumeBuilderDraft.Section("section","PROJECTS","",false,entries)));
        assertEquals(413,assertThrows(ResponseStatusException.class,()->ResumeBuilderDraft.encode(huge)).getStatusCode().value());
        assertTrue(rows.isEmpty());
    }
}

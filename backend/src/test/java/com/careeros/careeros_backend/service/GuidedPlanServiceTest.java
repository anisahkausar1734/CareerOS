package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.*;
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
import static com.careeros.careeros_backend.service.GuidedPlanData.*;

class GuidedPlanServiceTest {
    final String EMAIL="fixture@example.test";
    final User owner=User.builder().id("owner").email(EMAIL).isActive(true).authVersion(0L).ownershipSchema(1).build();
    final CentralAiPolicy policy=mock(CentralAiPolicy.class);
    final MongoTemplate mongo=mock(MongoTemplate.class);
    final UserRepository users=mock(UserRepository.class);
    final GuidedPlanContext context=mock(GuidedPlanContext.class);
    final GuidedPlanService svc=new GuidedPlanService(policy,mongo,users,context);
    GuidedPlanRecord state;
    @BeforeEach void bind(){
        OwnerTestContext.bind(owner);when(policy.localRelease()).thenReturn(true);when(policy.privateWorkspaceRelease(anyString())).thenCallRealMethod();when(users.findById("owner")).thenReturn(Optional.of(owner));when(context.current(any())).thenReturn("a".repeat(64));
        when(mongo.findOne(any(Query.class),eq(GuidedPlanRecord.class))).thenAnswer(i->{
            var q=i.<Query>getArgument(0).getQueryObject();return state!=null&&state.getEmail().equals(q.get("email"))&&state.getOwnerAccountId().equals(q.get("ownerAccountId"))&&state.getId().equals(q.get("_id"))?state:null;});
        when(mongo.insert(any(GuidedPlanRecord.class))).thenAnswer(i->{if(state!=null)throw new org.springframework.dao.DuplicateKeyException("fixture");state=i.getArgument(0);return state;});
        when(mongo.findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(GuidedPlanRecord.class))).thenAnswer(i->{
            var q=i.<Query>getArgument(0).getQueryObject();if(state==null||!state.getOwnerAccountId().equals(q.get("ownerAccountId"))||!state.getRevision().equals(q.get("revision")))return null;
            Document set=(Document)i.<Update>getArgument(1).getUpdateObject().get("$set");
            state=GuidedPlanRecord.builder().id(state.getId()).email(state.getEmail()).ownerAccountId(state.getOwnerAccountId()).revision((Long)set.get("revision")).plans((List<GuidedPlanRecord.Saved>)set.get("plans")).build();return state;});
    }
    @AfterEach void clear(){OwnerTestContext.clear();}
    static Plan plan(String status){return new Plan("project","My career plan","Practice on a small project.","Learn by building.",List.of("Recorded learning"),List.of("Document a real contribution"),List.of(new Task("project-1","Build a small project","Define scope","START_NOW",45,"One tested workflow","/projects",status,"2027-01-15"),new Task("custom-1","My own task","","NEXT",null,"",null,"TODO",null)));}
    @Test void boundedIdempotentCreateAndRevisionProgressPreservesOldContextUntilExplicitRefresh(){
        String id=UUID.randomUUID().toString();var request=new CreateRequest(id,plan("TODO"));
        var created=svc.create(EMAIL,request);assertEquals(created,svc.create(EMAIL,request));assertEquals("CURRENT",created.contextStatus());
        when(context.current(any())).thenReturn("b".repeat(64));assertEquals("STALE",svc.list(EMAIL).get(0).contextStatus());
        var progressed=svc.edit(EMAIL,id,new EditRequest(1L,false,plan("COMPLETED")));assertEquals(2,progressed.revision());assertEquals("STALE",progressed.contextStatus());assertEquals("COMPLETED",progressed.plan().tasks().get(0).status());assertEquals("a".repeat(64),state.getPlans().get(0).contextStamp());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.edit(EMAIL,id,new EditRequest(1L,false,plan("TODO")))).getStatusCode().value());
        var refreshed=svc.edit(EMAIL,id,new EditRequest(2L,true,plan("POSTPONED")));assertEquals(3,refreshed.revision());assertEquals("CURRENT",refreshed.contextStatus());
        assertEquals("b".repeat(64),state.getPlans().get(0).contextStamp());
        svc.delete(EMAIL,id,3L);assertTrue(svc.list(EMAIL).isEmpty());
    }
    @Test void ownerIsolationCapAndUnavailableContextAreNotInvented(){
        when(context.current(any())).thenReturn(null);String id=UUID.randomUUID().toString();
        var created=svc.create(EMAIL,new CreateRequest(id,plan("TODO")));assertEquals("UNKNOWN",created.contextStatus());
        for(int i=0;i<2;i++)svc.create(EMAIL,new CreateRequest(UUID.randomUUID().toString(),plan("TODO")));
        assertEquals(409,assertThrows(ResponseStatusException.class,()->svc.create(EMAIL,new CreateRequest(UUID.randomUUID().toString(),plan("TODO")))).getStatusCode().value());
        OwnerTestContext.clear();var other=User.builder().id("other").email("other@example.test").isActive(true).authVersion(0L).ownershipSchema(1).build();OwnerTestContext.bind(other);when(users.findById("other")).thenReturn(Optional.of(other));
        assertTrue(svc.list(other.getEmail()).isEmpty());assertEquals(404,assertThrows(ResponseStatusException.class,()->svc.delete(other.getEmail(),id,1L)).getStatusCode().value());
        when(policy.hosted()).thenReturn(true);assertEquals(503,assertThrows(ResponseStatusException.class,()->svc.list(other.getEmail())).getStatusCode().value());
    }
    @Test void exactTaskValidationAndStrictJsonRejectExternalOrHiddenFields(){
        Plan base=plan("TODO");Task task=base.tasks().get(0);
        for(Task malformed:List.of(new Task(task.id(),task.title(),"","NEXT",241,"",null,"TODO",null),
            new Task(task.id(),task.title(),"","NEXT",null,"","https://example.test","TODO",null),
            new Task(task.id(),task.title(),"","NEXT",null,"",null,"DONE",null),
            new Task(task.id(),task.title(),"","NEXT",null,"",null,"TODO","2027-02-30"))){
            assertThrows(ResponseStatusException.class,()->encode(new Plan("project","Plan","","",List.of(),List.of(),List.of(malformed))));
        }
        assertThrows(ResponseStatusException.class,()->encode(new Plan("project","Plan","","",List.of(),List.of(),List.of(task,task))));
        var mapper=new tools.jackson.databind.ObjectMapper();
        var node=(tools.jackson.databind.node.ObjectNode)mapper.valueToTree(new CreateRequest(UUID.randomUUID().toString(),base));
        ((tools.jackson.databind.node.ObjectNode)node.get("plan")).put("rawResume","PRIVATE");
        assertThrows(ResponseStatusException.class,()->validateRequest(node,true));
        assertEquals(base,decode(encode(base)));
        for(String path:List.of("/career-explorer","/roadmap?view=explore")){
            var linked=new Plan("compare","Explore","","",List.of(),List.of(),List.of(new Task("career-path","Explore directions","","NEXT",null,"",path,"TODO",null)));
            assertEquals(linked,decode(encode(linked)));
        }
    }
    @Test void actualMongoMappingAndPrivacyExportRoundTrip(){
        var conversions=org.springframework.data.mongodb.core.convert.MongoCustomConversions.create(adapter->{});
        var mapping=new org.springframework.data.mongodb.core.mapping.MongoMappingContext();
        mapping.setSimpleTypeHolder(conversions.getSimpleTypeHolder());mapping.afterPropertiesSet();
        var converter=new org.springframework.data.mongodb.core.convert.MappingMongoConverter(org.springframework.data.mongodb.core.convert.NoOpDbRefResolver.INSTANCE,mapping);converter.setCustomConversions(conversions);converter.afterPropertiesSet();
        var view=svc.create(EMAIL,new CreateRequest(UUID.randomUUID().toString(),plan("IN_PROGRESS")));
        Document raw=new Document();converter.write(state,raw);
        var restored=converter.read(GuidedPlanRecord.class,raw);assertEquals(state.getPlans(),restored.getPlans());
        var exported=GuidedPlanService.exportPlans(raw.get("plans"));assertEquals(view.plan(),exported.get(0).get("plan"));assertFalse(exported.get(0).containsKey("contextStamp"));assertFalse(exported.get(0).containsKey("planJson"));
        assertTrue(LocalPrivacyService.OWNED.contains("career_guided_plans"));
    }
    @Test void realContextChangesOnlyRelevantProfileAndProjectApplicationSignals(){
        var profiles=mock(StudentProfileRepository.class);var portfolio=mock(LocalPortfolioService.class);var apps=mock(ApplicationService.class);
        var service=new GuidedPlanContext(profiles,portfolio,apps);
        var profile=StudentProfile.builder().email(EMAIL).ownerAccountId("owner").currentYear("3rd Year").dreamRole("Backend Engineer").skills(List.of("Java")).fullName("PRIVATE NAME").build();
        when(profiles.findByEmailAndOwnerAccountId(EMAIL,"owner")).thenReturn(Optional.of(profile));
        when(portfolio.list(EMAIL)).thenReturn(List.of());when(apps.getApplications(EMAIL)).thenReturn(List.of());
        var first=service.current(OwnerScope.require(EMAIL));assertNotNull(first);
        profile.setFullName("Different private name");assertEquals(first,service.current(OwnerScope.require(EMAIL)));
        profile.setSkills(List.of("Java","SQL"));var second=service.current(OwnerScope.require(EMAIL));assertNotEquals(first,second);
        var app=Application.builder().id("private-application").status("APPLIED").company("PRIVATE COMPANY").build();
        when(apps.getApplications(EMAIL)).thenReturn(List.of(app));var third=service.current(OwnerScope.require(EMAIL));assertNotEquals(second,third);
        app.setCompany("Different company");assertEquals(third,service.current(OwnerScope.require(EMAIL)));
        app.setStatus("INTERVIEW");assertNotEquals(third,service.current(OwnerScope.require(EMAIL)));
        when(apps.getApplications(EMAIL)).thenThrow(new IllegalStateException("synthetic unavailable"));assertNull(service.current(OwnerScope.require(EMAIL)));
    }

    @Test void fullInvitePrivateWorkspaceStillRequiresExactCurrentOwnerAndActiveInvite(){
        when(policy.hosted()).thenReturn(true);
        when(policy.fullInviteFor(EMAIL)).thenReturn(true);
        assertDoesNotThrow(()->svc.list(EMAIL));
        assertEquals(401,assertThrows(ResponseStatusException.class,()->svc.list(EMAIL+"-other")).getStatusCode().value());
        when(policy.fullInviteFor(EMAIL)).thenReturn(false);
        assertEquals(503,assertThrows(ResponseStatusException.class,()->svc.list(EMAIL)).getStatusCode().value());
    }
}

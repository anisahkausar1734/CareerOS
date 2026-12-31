package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.UserRepository;
import org.junit.jupiter.api.*;
import org.bson.Document;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import static com.careeros.careeros_backend.service.NotificationData.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class NotificationServiceTest {
    final String EMAIL="fixture@example.test";
    final User owner=User.builder().id("owner").email(EMAIL).isActive(true).authVersion(0L).ownershipSchema(1).build();
    final CentralAiPolicy policy=mock(CentralAiPolicy.class);
    final MongoTemplate mongo=mock(MongoTemplate.class);
    final UserRepository users=mock(UserRepository.class);
    final ApplicationService applications=mock(ApplicationService.class);
    final GuidedPlanService guided=mock(GuidedPlanService.class);
    final ProfessionalRecordsService credentials=mock(ProfessionalRecordsService.class);
    final InterviewPracticeService interviews=mock(InterviewPracticeService.class);
    final LocalProgressObservationService progress=mock(LocalProgressObservationService.class);
    final NotificationService svc=new NotificationService(policy,mongo,users,applications,guided,credentials,interviews,progress);
    NotificationStateRecord state;
    final LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
    @BeforeEach void bind(){
        OwnerTestContext.bind(owner);when(policy.localRelease()).thenReturn(true);when(policy.privateWorkspaceRelease(anyString())).thenCallRealMethod();when(users.findById("owner")).thenReturn(Optional.of(owner));
        when(credentials.get(EMAIL)).thenReturn(new ProfessionalRecordsData.View(0,List.of()));
        when(mongo.findOne(any(Query.class),eq(NotificationStateRecord.class))).thenAnswer(i->{var q=i.<Query>getArgument(0).getQueryObject();return state!=null&&state.getId().equals(q.get("_id"))&&state.getEmail().equals(q.get("email"))&&state.getOwnerAccountId().equals(q.get("ownerAccountId"))?state:null;});
        when(mongo.insert(any(NotificationStateRecord.class))).thenAnswer(i->{if(state!=null)throw new org.springframework.dao.DuplicateKeyException("fixture");state=i.getArgument(0);return state;});
        when(mongo.findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(NotificationStateRecord.class))).thenAnswer(i->{
            var q=i.<Query>getArgument(0).getQueryObject();if(state==null||!state.getId().equals(q.get("_id"))||!state.getEmail().equals(q.get("email"))||!state.getOwnerAccountId().equals(q.get("ownerAccountId"))||!state.getRevision().equals(q.get("revision")))return null;
            Document set=(Document)i.<Update>getArgument(1).getUpdateObject().get("$set");
            state=NotificationStateRecord.builder().id(state.getId()).email(state.getEmail()).ownerAccountId(state.getOwnerAccountId()).revision((Long)set.get("revision")).preferences((Preferences)set.get("preferences")).markers((List<Marker>)set.get("markers")).build();return state;});
    }
    @AfterEach void clear(){OwnerTestContext.clear();}
    Application application(LocalDate date){return Application.builder().id("fictional-app").status("SAVED").deadline(date).tasks(List.of(new Application.Task("done","Private title",today,true))).build();}
    @Test void dedupReadArchiveDeleteAndReschedule(){
        when(applications.getApplications(EMAIL)).thenReturn(List.of(application(today.plusDays(1)),application(today.plusDays(1))));
        var first=svc.get(EMAIL);assertEquals(1,first.entries().size());assertEquals(1,first.unreadCount());assertNull(state);String id=first.entries().get(0).id();
        assertEquals("APPLICATION_DEADLINE",first.entries().get(0).kind());assertEquals("HIGH",first.entries().get(0).priority());assertNull(first.entries().get(0).occurredAt());
        var read=svc.update(EMAIL,new Mutation(0L,"READ",List.of(id),null));assertEquals(1,read.revision());assertEquals(0,read.unreadCount());
        assertTrue(svc.get(EMAIL).entries().get(0).read());assertThrows(ResponseStatusException.class,()->svc.update(EMAIL,new Mutation(0L,"READ",List.of(id),null)));
        var archived=svc.update(EMAIL,new Mutation(1L,"ARCHIVE",List.of(id),null));assertTrue(archived.entries().get(0).archived());
        var restored=svc.update(EMAIL,new Mutation(2L,"RESTORE",List.of(id),null));assertFalse(restored.entries().get(0).archived());
        var deleted=svc.update(EMAIL,new Mutation(3L,"DELETE",List.of(id),null));assertTrue(deleted.entries().isEmpty());assertTrue(svc.get(EMAIL).entries().isEmpty());
        when(applications.getApplications(EMAIL)).thenReturn(List.of(application(today.plusDays(2))));
        var changed=svc.get(EMAIL);assertEquals(1,changed.unreadCount());assertNotEquals(id,changed.entries().get(0).id());
        assertThrows(ResponseStatusException.class,()->svc.update(EMAIL,new Mutation(4L,"READ",List.of(id),null)));
    }
    @Test void disabledSourceAndUnavailableNotZeroClaim(){
        when(applications.getApplications(EMAIL)).thenThrow(new IllegalStateException("fixture"));
        var first=svc.get(EMAIL);assertTrue(first.unavailableCategories().contains("APPLICATIONS"));
        var prefs=new Preferences(false,false,false,false,false,7,"UTC");
        var saved=svc.update(EMAIL,new Mutation(0L,"SET_PREFERENCES",List.of(),prefs));assertEquals(1,saved.revision());assertEquals("UTC",saved.timeZone());assertTrue(saved.unavailableCategories().isEmpty());
        when(policy.hosted()).thenReturn(true);assertEquals(503,assertThrows(ResponseStatusException.class,()->svc.get(EMAIL)).getStatusCode().value());
    }
    @Test void sourceDatesCompletedTasksAndRecordedCompletionEvents(){
        Instant now=Instant.now().minusSeconds(60);
        var a=Application.builder().id("own-app").status("OFFER").offer(new Application.Offer(null,today.plusDays(1),today.plusDays(2),null))
            .rounds(List.of(new Application.Round("planned","private","ONLINE_ASSESSMENT",today.plusDays(1),"SCHEDULED",null),new Application.Round("done","private","TECHNICAL_INTERVIEW",today,"COMPLETED",null)))
            .tasks(List.of(new Application.Task("open","private task",today.minusDays(1),false),new Application.Task("done","private",today,true)))
            .communications(List.of(new Application.Communication("follow",today,"EMAIL",null,null,null,today,false,false))).build();
        var closed=Application.builder().id("closed").status("CLOSED").deadline(today).build();
        var expired=Application.builder().id("expired").status("SAVED").deadline(today.minusDays(1)).build();
        when(applications.getApplications(EMAIL)).thenReturn(List.of(a,closed,expired));
        var plan=new GuidedPlanData.Plan("prepare","Private plan","","",List.of(),List.of(),List.of(
            new GuidedPlanData.Task("task","Private","", "NEXT",null,"",null,"TODO",today.toString()),
            new GuidedPlanData.Task("done","Private","", "NEXT",null,"",null,"COMPLETED",today.toString())));
        when(guided.list(EMAIL)).thenReturn(List.of(new GuidedPlanService.View("plan",1,plan,now,now,"CURRENT")));
        when(credentials.get(EMAIL)).thenReturn(new ProfessionalRecordsData.View(1,List.of(new ProfessionalRecordsData.Entry("a1234567-1234-4234-8234-123456789abc","Private credential","CERTIFICATE","",null,today.toString(),"",null,List.of(),""))));
        when(interviews.list(EMAIL)).thenReturn(List.of(new InterviewPracticeService.History("interview",1,"GUIDED","COMPLETED",null,"v1",now,now,now,List.of(),0,null,false)));
        when(progress.list(EMAIL)).thenReturn(List.of(new LocalProgressObservationService.View("progress",1,new CareerProgressMetrics.Observation(now.toString(),"career-progress-v1",null,Map.of(),null,null))));
        var view=svc.get(EMAIL);assertTrue(view.unavailableCategories().isEmpty());
        assertEquals(Set.of("OFFER_DECISION","JOINING_DATE","RECRUITMENT_ASSESSMENT","APPLICATION_TASK","RECRUITER_FOLLOW_UP","GUIDED_TASK","CREDENTIAL_EXPIRY","INTERVIEW_COMPLETED","PROGRESS_SAVED"),view.entries().stream().map(Entry::kind).collect(java.util.stream.Collectors.toSet()));
        assertEquals(9,view.entries().size());assertEquals(2,view.entries().stream().filter(e->e.occurredAt()!=null&&e.dueDate()==null).count());
        String output=new tools.jackson.databind.ObjectMapper().writeValueAsString(view);assertFalse(output.contains("Private credential"));assertFalse(output.contains("private task"));
        var read=svc.update(EMAIL,new Mutation(0L,"READ_ALL",List.of(),null));assertEquals(0,read.unreadCount());
        var conversions=org.springframework.data.mongodb.core.convert.MongoCustomConversions.create(adapter->{});
        var mapping=new org.springframework.data.mongodb.core.mapping.MongoMappingContext();mapping.setSimpleTypeHolder(conversions.getSimpleTypeHolder());mapping.afterPropertiesSet();
        var converter=new org.springframework.data.mongodb.core.convert.MappingMongoConverter(org.springframework.data.mongodb.core.convert.NoOpDbRefResolver.INSTANCE,mapping);converter.setCustomConversions(conversions);converter.afterPropertiesSet();
        Document raw=new Document();converter.write(state,raw);var restored=converter.read(NotificationStateRecord.class,raw);
        assertEquals(state.getPreferences(),restored.getPreferences());assertEquals(state.getMarkers(),restored.getMarkers());assertEquals(state.getMarkers(),exportMarkers(raw.get("markers")));
    }
    @Test void ownershipAndValidation(){
        when(applications.getApplications(EMAIL)).thenReturn(List.of(application(today)));
        String old=svc.get(EMAIL).entries().get(0).id();svc.update(EMAIL,new Mutation(0L,"READ",List.of(old),null));
        OwnerTestContext.clear();var replacement=User.builder().id("replacement").email(EMAIL).isActive(true).authVersion(0L).ownershipSchema(1).build();OwnerTestContext.bind(replacement);when(users.findById("replacement")).thenReturn(Optional.of(replacement));
        var other=svc.get(EMAIL);assertEquals(0,other.revision());assertNotEquals(old,other.entries().get(0).id());assertFalse(other.entries().get(0).read());
        assertThrows(ResponseStatusException.class,()->svc.update(EMAIL,new Mutation(0L,"DELETE",List.of(old),null)));
        assertThrows(ResponseStatusException.class,()->preferences(new Preferences(true,true,true,true,true,2,"invalid")));
        var mapper=new tools.jackson.databind.ObjectMapper();assertThrows(ResponseStatusException.class,()->validateRequest(mapper.readTree("{\"expectedRevision\":0,\"action\":\"READ_ALL\",\"ids\":[],\"preferences\":null,\"hidden\":true}")));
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

package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
class AiFeatureContextTest {
    static final String EMAIL="fixture@example.test";
    final StudentProfileRepository profiles=mock(StudentProfileRepository.class);
    final LocalRoadmapService roadmap=mock(LocalRoadmapService.class);
    final ApplicationService tracker=mock(ApplicationService.class);
    final InterviewPracticeService practice=mock(InterviewPracticeService.class);
    final com.careeros.careeros_backend.repository.ResumeRepository resumes=mock(com.careeros.careeros_backend.repository.ResumeRepository.class);
    final ResumePortfolioService resumePortfolio=mock(ResumePortfolioService.class);
    final LocalPortfolioService portfolio=mock(LocalPortfolioService.class);
    final CareerProgressMetrics progress=mock(CareerProgressMetrics.class);
    final AiFeatureContext context=new AiFeatureContext(profiles,roadmap,tracker,practice,resumes,resumePortfolio,portfolio,progress);
    @BeforeEach void bind(){OwnerTestContext.bind(User.builder().id("owner").email(EMAIL).isActive(true).authVersion(0L).ownershipSchema(1).build());}
    @AfterEach void clear(){OwnerTestContext.clear();}
    AiCopilotProtocol.Input input(String feature,boolean include,String id,Long revision){return AiCopilotProtocol.input(new AiCopilotProtocol.PreviewRequest(UUID.randomUUID().toString(),"What should I study?","ENGLISH",false,false,feature,include,id,revision,null,null,null));}
    static String json(Object value){return new ObjectMapper().writeValueAsString(value);}
    @Test void skillGapOnlyReviewedRubricLabelsNoStaleExplorationRole(){
        var profile=StudentProfile.builder().email(EMAIL).ownerAccountId("owner").fullName("PRIVATE NAME").dreamRole("Backend Developer").skills(List.of("Java","SECRET USER SKILL")).build();
        when(profiles.findByEmailAndOwnerAccountId(EMAIL,"owner")).thenReturn(Optional.of(profile));
        var out=context.build(OwnerScope.require(EMAIL),input("SKILL_GAP",true,null,null));
        assertEquals("AVAILABLE",out.get("status"));assertEquals("Backend Engineer",out.get("recognizedTargetRole"));assertTrue(out.containsKey("weightedDeclaredCoveragePercent"));
        assertFalse(json(out).contains("SECRET"));assertFalse(json(out).contains("PRIVATE"));
        profile.setExploring(true);assertEquals(Map.of("status","NOT_AVAILABLE"),context.build(OwnerScope.require(EMAIL),input("SKILL_GAP",true,null,null)));
        verifyNoInteractions(roadmap,tracker,practice);
    }
    @Test void roadmapUsesActualCompletionCountsNeverRawMilestonesOrToken(){
        var p=StudentProfile.builder().email(EMAIL).ownerAccountId("owner").dreamRole("Backend Developer").build();
        when(profiles.findByEmailAndOwnerAccountId(EMAIL,"owner")).thenReturn(Optional.of(p));
        var plan=new LocalRoadmapService.Plan("READY","Private narrative","Backend Engineer","local-roadmap-v1","PRIVATE_TOKEN",50,
            List.of(new LocalRoadmapService.Milestone("PRIVATE-ID",1,"foundation","PRIVATE TITLE","PRIVATE DESCRIPTION",true)),100,1,"PRIVATE ACTION",List.of(),List.of(),List.of());
        when(roadmap.get(EMAIL)).thenReturn(plan);
        var out=context.build(OwnerScope.require(EMAIL),input("ROADMAP",true,null,null));
        assertEquals(1,out.get("recordedCompletedMilestones"));assertEquals(1,out.get("currentMilestoneCount"));assertFalse(json(out).contains("PRIVATE"));
        p.setExploring(true);assertEquals("NOT_AVAILABLE",context.build(OwnerScope.require(EMAIL),input("ROADMAP",true,null,null)).get("status"));
        verify(roadmap,times(1)).get(EMAIL);
    }
    @Test void trackerSelectedRevisionAndHomeAggregateNeverNamesOrNotes(){
        var row=Application.builder().id("private-app").company("SECRET COMPANY").role("SECRET TITLE").notes("SECRET NOTE").status("APPLIED").revision(2L)
            .tasks(List.of(new Application.Task("private-task","SECRET TASK",null,true))).build();
        when(tracker.owned(any(),eq("private-app"))).thenReturn(row);when(tracker.getApplications(EMAIL)).thenReturn(List.of(row));
        var out=context.build(OwnerScope.require(EMAIL),input("TRACKER",true,"private-app",2L));
        assertEquals("APPLIED",out.get("recordedCurrentStatus"));assertEquals(1L,out.get("recordedCompletedTaskCount"));assertFalse(json(out).contains("SECRET"));assertFalse(json(out).contains("private-app"));
        assertEquals(409,assertThrows(ResponseStatusException.class,()->context.build(OwnerScope.require(EMAIL),input("TRACKER",true,"private-app",1L))).getStatusCode().value());
        when(profiles.findByEmailAndOwnerAccountId(EMAIL,"owner")).thenReturn(Optional.empty());
        var home=context.build(OwnerScope.require(EMAIL),input("HOME",true,null,null));assertFalse(json(home).contains("SECRET"));
        assertTrue(json(home).contains("NOT_AVAILABLE"));assertTrue(json(home).contains("APPLIED"));
    }
    @Test void interviewCountsNoAnswersOrHiddenSimulationResult(){
        String id=UUID.randomUUID().toString();
        var row=new InterviewPracticeService.SessionView(id,3L,"SIMULATION","IN_PROGRESS",null,"interview-practice-v1",Instant.now(),Instant.now(),null,
            List.of("q1","q2"),0,List.of(),List.of(new InterviewPracticeState.Response("q1","ANSWERED",null,"2",null,null,false,"SECRET NOTE")),
            new InterviewPracticeState.Summary(2,1,0,1,1,null,0,0,0),true);
        when(practice.get(EMAIL,id)).thenReturn(row);
        var out=context.build(OwnerScope.require(EMAIL),input("INTERVIEW",true,id,3L));
        assertEquals(1,out.get("authoredObjectiveAnswered"));assertFalse(out.containsKey("authoredObjectiveCorrect"));assertFalse(json(out).contains(id));
        assertThrows(ResponseStatusException.class,()->context.build(OwnerScope.require(EMAIL),input("INTERVIEW",true,id,2L)));
        assertFalse(json(out).contains("SECRET NOTE"));
    }
    @Test void explicitOffReadsNoFeatureRecords(){
        assertTrue(context.build(OwnerScope.require(EMAIL),input("HOME",false,null,null)).isEmpty());
        verifyNoInteractions(profiles,roadmap,tracker,practice);
    }
    AiCopilotProtocol.Input dated(String feature,String id,String version){
        return AiCopilotProtocol.input(new AiCopilotProtocol.PreviewRequest(UUID.randomUUID().toString(),"How can I improve?","ENGLISH",false,false,feature,true,id,null,null,null,null,version));
    }
    @Test void emptyDeclaredSkillsAreNotZeroEvidence(){
        assertEquals(Map.of("status","NOT_AVAILABLE"),AiFeatureContext.gap(StudentProfile.builder().dreamRole("Backend Engineer").skills(List.of()).build()));
    }
    @Test void primaryResumeExactOwnerTimestampAndOnlyStableCueStatuses(){
        LocalDateTime version=LocalDateTime.parse("2026-12-22T10:00:00");
        var row=Resume.builder().email(EMAIL).ownerAccountId("owner").uploadedAt(version).pdfBytes(new byte[]{1}).resumeText("SECRET NAME\nEducation\nB.Tech\nSkills\nJava\nProjects\nBuilt a database").resumeFileName("SECRET.pdf").pageCount(1).pagesWithUsableText(1).build();
        when(resumes.findByEmailAndOwnerAccountId(EMAIL,"owner")).thenReturn(Optional.of(row));
        var in=dated("RESUME_CENTER","PRIMARY","2026-12-22T10:00:00");
        var contextMap=context.build(OwnerScope.require(EMAIL),in);
        String payload=AiCopilotProtocol.prompt("owner",CentralAiPolicy.MODEL,in,null,contextMap,Map.of()).userPayload();
        assertTrue(payload.contains("localTextCueStatuses"));assertFalse(payload.contains("SECRET"));assertFalse(payload.contains("2026-12-22"));assertFalse(payload.contains("PRIMARY"));assertFalse(payload.contains("reviewScore"));
        assertEquals(409,assertThrows(ResponseStatusException.class,()->context.build(OwnerScope.require(EMAIL),dated("RESUME_CENTER","PRIMARY","2026-12-22T11:00"))).getStatusCode().value());
        row.setOwnerAccountId("other");assertEquals(404,assertThrows(ResponseStatusException.class,()->context.build(OwnerScope.require(EMAIL),in)).getStatusCode().value());
        verifyNoInteractions(profiles,resumePortfolio,portfolio);
    }
    @Test void projectPrivateFieldsAndVersionNeverLeavePreview(){
        LocalDateTime version=LocalDateTime.parse("2026-12-22T10:00");
        var row=new LocalPortfolioService.Entry("private-record","SECRET NAME","SECRET DESCRIPTION",List.of("Java","SECRET TECH"),"IN_PROGRESS","https://private.example","SECRET URL",version,version,"SECRET CONTRIBUTION","SECRET OUTCOME",List.of("readme"),null);
        when(portfolio.get(EMAIL,"private-record")).thenReturn(row);
        var in=dated("PROJECT_INTELLIGENCE","private-record","2026-12-22T10:00:00");
        var safe=context.build(OwnerScope.require(EMAIL),in);
        var prompt=AiCopilotProtocol.prompt("owner",CentralAiPolicy.MODEL,in,null,safe,Map.of());
        assertEquals("copilot-safe-v3",in.version());assertEquals(1,safe.get("recognizedDeclaredTechnologyCount"));assertEquals(List.of("java"),safe.get("selfReportedRecognizedTechnologyLabels"));
        assertFalse(prompt.userPayload().contains("SECRET"));assertFalse(prompt.userPayload().contains("private-record"));assertFalse(prompt.userPayload().contains("2026-12-22"));
        Map<String,Object> changed=new LinkedHashMap<>(safe);changed.put("_localSnapshot","different-snapshot");
        var changedPrompt=AiCopilotProtocol.prompt("owner",CentralAiPolicy.MODEL,in,null,changed,Map.of());
        assertEquals(prompt.userPayload(),changedPrompt.userPayload());assertNotEquals(prompt.fingerprint(),changedPrompt.fingerprint());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->context.build(OwnerScope.require(EMAIL),dated("PROJECT_INTELLIGENCE","private-record","2026-12-22T10:01"))).getStatusCode().value());
    }
    @Test void genericScopesRejectRecordContextAndReadNothing(){
        for(String f:List.of("RESUME_CREATE","JOBS","INTERNSHIPS","OPPORTUNITY_ANALYZE","EXPLORER")){
            var in=input(f,false,null,null);assertEquals("copilot-safe-v3",in.version());assertTrue(context.build(OwnerScope.require(EMAIL),in).isEmpty());
            assertThrows(ResponseStatusException.class,()->input(f,true,null,null));
        }
        verifyNoInteractions(profiles,resumes,resumePortfolio,portfolio,roadmap,tracker,practice);
    }
}

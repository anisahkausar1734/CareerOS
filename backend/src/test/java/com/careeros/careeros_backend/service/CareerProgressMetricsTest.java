package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import org.junit.jupiter.api.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class CareerProgressMetricsTest {
    final String EMAIL="fixture@example.test";
    final StudentProfileRepository profiles=mock(StudentProfileRepository.class);
    final LocalRoadmapService roadmap=mock(LocalRoadmapService.class);
    final LocalResumeReviewService resume=mock(LocalResumeReviewService.class);
    final ResumePortfolioService variants=mock(ResumePortfolioService.class);
    final LocalPortfolioService projects=mock(LocalPortfolioService.class);
    final InterviewPracticeService interviews=mock(InterviewPracticeService.class);
    final ApplicationService applications=mock(ApplicationService.class);
    final GuidedPlanService guided=mock(GuidedPlanService.class);
    final CareerProgressMetrics svc=new CareerProgressMetrics(profiles,roadmap,resume,variants,projects,interviews,applications,guided);
    final StudentProfile profile=StudentProfile.builder().email(EMAIL).ownerAccountId("owner").fullName("PRIVATE NAME").currentYear("3rd Year").dreamRole("Backend Developer").skills(List.of("Java","JS","JavaScript")).nextGoal("FIND_INTERNSHIP").build();
    @BeforeEach void bind(){OwnerTestContext.bind(User.builder().id("owner").email(EMAIL).isActive(true).authVersion(0L).ownershipSchema(1).build());when(profiles.findByEmailAndOwnerAccountId(EMAIL,"owner")).thenReturn(Optional.of(profile));}
    @AfterEach void clear(){OwnerTestContext.clear();}
    LocalRoadmapService.Plan plan(String id,boolean done){return new LocalRoadmapService.Plan("READY","PRIVATE MESSAGE","Backend Engineer","local-roadmap-v1","PRIVATE TOKEN",null,List.of(new LocalRoadmapService.Milestone(id,1,"foundation","PRIVATE TITLE","PRIVATE DESCRIPTION",done)),null,done?1:0,"PRIVATE NEXT",List.of(),List.of(),List.of());}
    @Test void realIndependentCountsAndNoRawRecordsOrScores(){
        when(roadmap.get(EMAIL)).thenReturn(plan("a".repeat(64),true));
        var primary=Resume.builder().uploadedAt(LocalDateTime.now()).pdfBytes(new byte[]{1}).resumeText("PRIVATE NAME\nSkills\nJava").resumeFileName("PRIVATE.pdf").pageCount(1).pagesWithUsableText(1).build();
        when(resume.review(EMAIL)).thenReturn(LocalResumeReviewService.reviewDocument(primary,null,"","Not provided",false));
        when(variants.list(EMAIL)).thenReturn(List.of(new ResumePortfolioService.Metadata(UUID.randomUUID().toString(),"PRIVATE PDF",LocalDateTime.now(),1,1,true)));
        var project=new LocalPortfolioService.Entry("private-project","PRIVATE PROJECT","PRIVATE DESCRIPTION",List.of("Java"),"COMPLETED","https://private.example",null,LocalDateTime.now(),LocalDateTime.now(),"PRIVATE CONTRIBUTION","PRIVATE ACHIEVEMENT",List.of("readme"),null);
        when(projects.list(EMAIL)).thenReturn(List.of(project));
        var session=new InterviewPracticeService.History(UUID.randomUUID().toString(),2L,"GUIDED","COMPLETED",null,"interview-practice-v1",Instant.now(),Instant.now(),Instant.now(),List.of("q1","q2"),0,new InterviewPracticeState.Summary(2,2,0,0,1,1,1,1,0),false);
        when(interviews.list(EMAIL)).thenReturn(List.of(session));
        var a=Application.builder().id("private-app-one").company("PRIVATE COMPANY").status("APPLIED").applicationDate(LocalDate.of(2026,12,28)).build();
        var b=Application.builder().id("private-app-two").status("INTERVIEW").statusHistory(List.of(new Application.StatusTransition("SAVED","APPLIED",Instant.now()))).build();
        when(applications.getApplications(EMAIL)).thenReturn(List.of(a,b));
        when(guided.progressCounts(any())).thenReturn(new GuidedPlanService.ProgressCounts(1,3,2));
        var o=svc.current(OwnerScope.require(EMAIL),"INDUSTRY_INTERNSHIP");var m=o.metrics();
        assertEquals("Backend Engineer",o.context().recognizedRole());assertEquals("Third year",o.context().academicStage());assertEquals(2,m.get("recordedSkills"));
        assertEquals(1,m.get("roadmapChecked"));assertEquals(1,m.get("roadmapTotal"));assertEquals(2,m.get("resumesSaved"));assertEquals(2,m.get("resumesTextAvailable"));
        assertEquals(1,m.get("projectsMarkedCompleted"));assertEquals(1,m.get("projectImprovementChecks"));assertEquals(1,m.get("interviewSessionsCompleted"));assertEquals(1,m.get("interviewObjectiveAnswered"));assertEquals(1,m.get("interviewWrittenSelfReviewed"));
        assertEquals(2,m.get("applicationsTracked"));assertEquals(1,m.get("applicationsCurrentlyApplied"));assertEquals(1,m.get("applicationsCurrentlyInterview"));assertEquals(2,m.get("applicationsRecordedApplied"));assertEquals(1,m.get("applicationsWithRecordedDate"));assertEquals(2,m.get("guidedTasksCompleted"));
        String json=CareerProgressMetrics.encode(o);assertFalse(json.contains("PRIVATE"));assertFalse(json.contains("private-app"));assertFalse(json.contains("reviewScore"));assertEquals(o,CareerProgressMetrics.decode(json));
        var safe=svc.aiContext(OwnerScope.require(EMAIL));String outgoing=new tools.jackson.databind.ObjectMapper().writeValueAsString(safe);assertFalse(outgoing.contains("observedAt"));assertFalse(outgoing.contains("comparisonKey"));assertFalse(outgoing.contains("PRIVATE"));
        var input=AiCopilotProtocol.input(new AiCopilotProtocol.PreviewRequest(UUID.randomUUID().toString(),"What should I focus on?","ENGLISH",false,false,"PROGRESS",true,null,null,null,null,null));
        assertEquals("copilot-safe-v3",input.version());var prompt=AiCopilotProtocol.prompt("owner",CentralAiPolicy.MODEL,input,null,safe,Map.of());assertTrue(prompt.userPayload().contains("CURRENT_GENERAL_PROGRESS_COUNTS"));assertFalse(prompt.userPayload().contains("PRIVATE"));
    }
    @Test void compareOnlySamePurposeRoleDefinitionsAndRoadmapSet(){
        when(roadmap.get(EMAIL)).thenReturn(plan("a".repeat(64),false));var before=svc.current(OwnerScope.require(EMAIL),"GENERAL");
        when(roadmap.get(EMAIL)).thenReturn(plan("a".repeat(64),true));var after=svc.current(OwnerScope.require(EMAIL),"GENERAL");
        assertTrue(CareerProgressMetrics.comparable(before,after,"roadmapChecked"));
        when(roadmap.get(EMAIL)).thenReturn(plan("b".repeat(64),true));var changed=svc.current(OwnerScope.require(EMAIL),"GENERAL");
        assertFalse(CareerProgressMetrics.comparable(before,changed,"roadmapChecked"));assertTrue(CareerProgressMetrics.comparable(before,changed,"recordedSkills"));
        assertFalse(CareerProgressMetrics.comparable(before,svc.current(OwnerScope.require(EMAIL),"HIGHER_STUDIES"),"recordedSkills"));
        profile.setDreamRole("Unknown fictional role");var unsupported=svc.current(OwnerScope.require(EMAIL),"GENERAL");assertNull(unsupported.comparisonKey());assertNull(unsupported.metrics().get("roleMatchedRequirements"));
    }
    @Test void knownZeroVsUnavailableAndEmptyDeclaredSkillsAreDifferent(){
        profile.setSkills(List.of());when(projects.list(EMAIL)).thenReturn(List.of());when(applications.getApplications(EMAIL)).thenThrow(new IllegalStateException("fixture unavailable"));
        var result=svc.current(OwnerScope.require(EMAIL),"GENERAL");
        assertEquals(0,result.metrics().get("recordedSkills"));assertNull(result.metrics().get("roleMatchedRequirements"));assertEquals(0,result.metrics().get("projectsRecorded"));assertNull(result.metrics().get("applicationsTracked"));
        assertThrows(org.springframework.web.server.ResponseStatusException.class,()->svc.current(OwnerScope.require(EMAIL),"INVENTED"));
    }
}

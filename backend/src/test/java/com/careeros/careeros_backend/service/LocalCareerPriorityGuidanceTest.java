package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.repository.*;
import org.junit.jupiter.api.*;
import java.time.Year;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LocalCareerPriorityGuidanceTest {
    private static final String EMAIL="synthetic-priority@example.test", OWNER="owner-priority";
    private final LocalSkillGapService gaps=mock(LocalSkillGapService.class);
    private final LocalRoadmapService roadmap=mock(LocalRoadmapService.class);
    private final LocalResumeReviewService resume=mock(LocalResumeReviewService.class);
    private final LocalPortfolioService portfolio=mock(LocalPortfolioService.class);
    private final ApplicationRepository apps=mock(ApplicationRepository.class);
    private final StudentProfileRepository profiles=mock(StudentProfileRepository.class);
    private final ResumeRepository resumes=mock(ResumeRepository.class);
    private final LocalCareerCopilotService service=new LocalCareerCopilotService(gaps,roadmap,resume,portfolio,apps,profiles,resumes);

    @BeforeEach void bind(){OwnerTestContext.bind(User.builder().email(EMAIL).id(OWNER).isActive(true).authVersion(0L).ownershipSchema(1).build());}
    @AfterEach void clear(){OwnerTestContext.clear();}
    private LocalCareerCopilotService.Answer ask(String q){return service.ask(EMAIL,new LocalCareerCopilotService.Request(q));}
    private StudentProfile profile(String year,String role,String goal,Integer hours,List<String> skills){
        var p=StudentProfile.builder().email(EMAIL).ownerAccountId(OWNER).currentYear(year).dreamRole(role).nextGoal(goal).weeklyHours(hours).skills(skills).graduationYear(Year.now().getValue()+1).build();
        when(profiles.findByEmailAndOwnerAccountId(EMAIL,OWNER)).thenReturn(Optional.of(p));
        return p;
    }
    private LocalPortfolioService.Entry project(String status){
        return new LocalPortfolioService.Entry("fictional-id","Sensitive synthetic project name",null,List.of(),status,null,null,null,null,null,null,List.of(),null);
    }
    private void shortSupported(LocalCareerCopilotService.Answer a){
        assertEquals("PRIORITIES",a.topic());assertTrue(a.supported());
        long steps=a.response().lines().filter(x->x.matches("[1-3]\\. .+")).count();
        assertTrue(steps>=2&&steps<=3);assertTrue(a.response().length()<900,a.response());
    }
    @Test void screenshotAndCommonCareerPriorityWordingClassifyWithoutBroadFactualMatch(){
        for(String q:List.of("I am in 3rd year of my college...what should I priortize?", "What should I prioritise?", "What should I prioritize?", "What should I focus on?", "What are my priorities?", "What should I do next?", "As a third-year student, what should I focus on?", "What should I focus on as a third-year student?", "What should I prioritize in my final year?", "What should I focus on for placements?", "I'm in my 2nd year of college, what should I focus on now?"))
            assertEquals(LocalCareerCopilotService.Topic.PRIORITIES,LocalCareerCopilotService.topic(q),q);
        for(String q:List.of("What is priority scheduling in operating systems?", "What should I focus on for my physics exam?", "What should I prioritize for dinner?", "What are priorities in Linux scheduling?", "What should I do?", "What is the capital of France?"))
            assertFalse(ask(q).supported(),q);
        assertEquals(LocalCareerCopilotService.Topic.RESUME,LocalCareerCopilotService.topic("What should I prioritize in my resume?"));
        assertEquals(LocalCareerCopilotService.Topic.SKILLS,LocalCareerCopilotService.topic("What skills should I prioritize?"));
        assertEquals(LocalCareerCopilotService.Topic.PROJECTS,LocalCareerCopilotService.topic("What projects should I build?"));
        verifyNoInteractions(profiles,resumes,portfolio,gaps,roadmap,resume,apps);
    }
    @Test void thirdYearUsesCurrentRoleTimeProjectEvidenceAndGoalsWithoutPrivateTextExposure(){
        var p=profile("3rd Year","AI/ML Engineer","FIND_INTERNSHIP",4,List.of("Python","SQL"));
        when(portfolio.list(EMAIL)).thenReturn(List.of(project("IN_PROGRESS")));
        when(resumes.existsByEmailAndOwnerAccountIdAndPdfBytesIsNotNull(EMAIL,OWNER)).thenReturn(true);
        var a=ask("I am in 3rd year of my college...what should I priortize?");shortSupported(a);
        for(String expected:List.of("third year","AI/ML Engineer","4 h/week","graduation recorded: "+p.getGraduationYear(),"Git","in progress","Verify eligibility","Review your resume"))assertTrue(a.response().contains(expected),a.response());
        assertFalse(a.response().contains("Sensitive synthetic"));assertFalse(a.response().contains("hire"));
        assertTrue(a.links().stream().anyMatch(l->l.path().equals("/internships")));
        verify(profiles).findByEmailAndOwnerAccountId(EMAIL,OWNER);verify(resumes).existsByEmailAndOwnerAccountIdAndPdfBytesIsNotNull(EMAIL,OWNER);verify(portfolio).list(EMAIL);
        verifyNoMoreInteractions(profiles,resumes,portfolio);verifyNoInteractions(gaps,roadmap,resume,apps);
        assertEquals("3rd Year",p.getCurrentYear());assertEquals(List.of("Python","SQL"),p.getSkills());
    }
    @Test void eachYearGetsDistinctGuidanceAndNoUnneededResumeReads(){
        profile("1st Year","Software Engineer",null,2,List.of("Java"));var first=ask("What should I prioritize?");shortSupported(first);
        assertTrue(first.response().contains("first year"));assertTrue(first.response().contains("foundation"));assertTrue(first.response().contains("one small task at a time"));
        profile("2nd Year","Software Engineer",null,5,List.of("Java"));var second=ask("What should I focus on?");shortSupported(second);
        assertTrue(second.response().contains("second year"));assertTrue(second.response().contains("internship requirements"));verifyNoInteractions(resumes);
        profile("3rd Year","Software Engineer",null,5,List.of("Java"));var third=ask("What should I focus on?");shortSupported(third);
        assertTrue(third.response().contains("third year"));assertTrue(third.response().contains("Create a concise resume"));
        profile("4th Year","Software Engineer","PREPARE_PLACEMENTS",5,List.of("Java"));var fourth=ask("What should I focus on?");shortSupported(fourth);
        assertTrue(fourth.response().contains("final year"));assertTrue(fourth.response().contains("coding task"));
        assertEquals(4,new HashSet<>(List.of(first.response(),second.response(),third.response(),fourth.response())).size());
        verifyNoInteractions(gaps,roadmap,resume,apps);
    }
    @Test void stageMismatchIsVisibleAndPreservesSavedProfile(){
        var p=profile("1st Year","Backend Engineer","HIGHER_STUDIES",0,List.of("Java"));
        var a=ask("What should I prioritize in my final year?");shortSupported(a);
        for(String x:List.of("final year","profile says first year","uses the year in your question","official prerequisites","0 hours"))assertTrue(a.response().contains(x),a.response());
        assertTrue(a.links().stream().anyMatch(l->l.path().equals("/profile/edit")));assertEquals("1st Year",p.getCurrentYear());
        verify(profiles).findByEmailAndOwnerAccountId(EMAIL,OWNER);verifyNoMoreInteractions(profiles);
    }
    @Test void undecidedAndNoProfileDoNotInventSkillsRolesOrEvidence(){
        var none=ask("What should I prioritize?");shortSupported(none);assertTrue(none.evidence().isEmpty());assertTrue(none.response().contains("not saved"));assertTrue(none.response().contains("Explore two career paths"));
        verifyNoInteractions(portfolio,resumes,gaps,roadmap,resume,apps);
        var p=profile("3rd Year","Backend Engineer","NOT_SURE",3,List.of());p.setExploring(true);
        var exploring=ask("What should I prioritize?");shortSupported(exploring);assertFalse(exploring.response().contains("Backend Engineer"));assertTrue(exploring.response().contains("Compare two career paths"));
        assertTrue(exploring.links().stream().anyMatch(l->l.path().equals("/career-explorer")));
        assertFalse(exploring.evidence().contains("Current role skill rubric"));
    }
    @Test void incorrectOwnerIsNeverUsedAsProfileOrEvidence(){
        var p=profile("4th Year","Backend Engineer","FIND_INTERNSHIP",4,List.of("Java"));p.setOwnerAccountId("different-owner");
        var a=ask("What should I prioritize?");shortSupported(a);assertTrue(a.evidence().isEmpty());assertFalse(a.response().contains("Backend Engineer"));
        verifyNoInteractions(portfolio,resumes,gaps,roadmap,resume,apps);
    }
}

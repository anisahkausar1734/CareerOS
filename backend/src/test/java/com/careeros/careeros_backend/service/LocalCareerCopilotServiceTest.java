package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.dto.SkillGapResponse;
import com.careeros.careeros_backend.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LocalCareerCopilotServiceTest {
    @Test void originalQuestionsClassifyIntoSupportedTopics(){
        assertEquals(LocalCareerCopilotService.Topic.INTERVIEW_OUTCOMES,LocalCareerCopilotService.topic("Why am I not getting interviews?"));
        assertEquals(LocalCareerCopilotService.Topic.SKILLS,LocalCareerCopilotService.topic("What skills should I learn next?"));
        assertEquals(LocalCareerCopilotService.Topic.COMPANY,LocalCareerCopilotService.topic("How can I reach my dream company?"));
        assertEquals(LocalCareerCopilotService.Topic.PROFILE,LocalCareerCopilotService.topic("How strong is my profile?"));
        assertEquals(LocalCareerCopilotService.Topic.PROJECTS,LocalCareerCopilotService.topic("What projects should I build?"));
        assertEquals(LocalCareerCopilotService.Topic.RESUME,LocalCareerCopilotService.topic("How can I improve my resume?"));
        assertEquals(LocalCareerCopilotService.Topic.ROADMAP,LocalCareerCopilotService.topic("What is my roadmap?"));
        assertEquals(LocalCareerCopilotService.Topic.UNSUPPORTED,LocalCareerCopilotService.topic("What is the capital of France?"));
    }
    @Test void missingAndUnsupportedQuestionsAvoidUnrelatedPrivateReads(){
        var gaps=mock(LocalSkillGapService.class);var roadmap=mock(LocalRoadmapService.class);var resume=mock(LocalResumeReviewService.class);var portfolio=mock(LocalPortfolioService.class);var apps=mock(ApplicationRepository.class);
        var profiles=mock(StudentProfileRepository.class);var resumes=mock(ResumeRepository.class);
        var service=new LocalCareerCopilotService(gaps,roadmap,resume,portfolio,apps,profiles,resumes);
        assertFalse(service.ask("fictional@example.test",new LocalCareerCopilotService.Request("What is the capital of France?")).supported());
        assertThrows(ResponseStatusException.class,()->service.ask("fictional@example.test",new LocalCareerCopilotService.Request("a".repeat(501))));
        verifyNoInteractions(gaps,roadmap,resume,portfolio,apps,profiles,resumes);
        when(gaps.get("fictional@example.test")).thenReturn(SkillGapResponse.builder().analysisStatus("ROLE_REQUIRED").scoreExplanation("Choose a role.").build());
        var answer=service.ask("fictional@example.test",new LocalCareerCopilotService.Request("What skills should I learn next?"));
        assertTrue(answer.response().contains("Choose a role"));assertFalse(answer.response().contains("%"));verifyNoInteractions(roadmap,resume,portfolio,apps);
    }
}

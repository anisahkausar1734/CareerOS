package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Invalid journey fields must fail before account evidence reads or persistence. */
class JourneyInputValidationTest {
    private static final String EMAIL="fictional@example.test";
    @Test void malformedRoadmapIdentifiersRejectedBeforeEvidenceOrCompletionReads(){
        var gaps=mock(LocalSkillGapService.class);
        var completions=mock(LocalRoadmapCompletionRepository.class);
        var service=new LocalRoadmapService(gaps,completions);
        String valid="a".repeat(64);
        for(String malformed:Arrays.asList(null,""," ", "A".repeat(64),"a".repeat(63),"a".repeat(65),"invalid", "x".repeat(10000))){
            var first=assertThrows(ResponseStatusException.class,()->service.update(EMAIL,new LocalRoadmapService.ProgressRequest(malformed,valid,true)));
            assertEquals(400,first.getStatusCode().value());
            var second=assertThrows(ResponseStatusException.class,()->service.update(EMAIL,new LocalRoadmapService.ProgressRequest(valid,malformed,false)));
            assertEquals(400,second.getStatusCode().value());
        }
        assertEquals(400,assertThrows(ResponseStatusException.class,()->service.update(EMAIL,new LocalRoadmapService.ProgressRequest(valid,valid,null))).getStatusCode().value());
        verifyNoInteractions(gaps,completions);
    }
    @Test void invalidCopilotQuestionsDoNotReadPrivateEvidence(){
        var gaps=mock(LocalSkillGapService.class);var roadmap=mock(LocalRoadmapService.class);
        var resume=mock(LocalResumeReviewService.class);var portfolio=mock(LocalPortfolioService.class);var apps=mock(ApplicationRepository.class);
        var profiles=mock(StudentProfileRepository.class);var resumes=mock(ResumeRepository.class);
        var service=new LocalCareerCopilotService(gaps,roadmap,resume,portfolio,apps,profiles,resumes);
        for(String invalid:Arrays.asList(null,""," \u00a0 ","question\000","question\u0085","x".repeat(501))){
            assertEquals(400,assertThrows(ResponseStatusException.class,()->service.ask(EMAIL,new LocalCareerCopilotService.Request(invalid))).getStatusCode().value());
        }
        verifyNoInteractions(gaps,roadmap,resume,portfolio,apps,profiles,resumes);
    }
    @Test void invalidInternshipRoleDoesNotReadPrivateEvidence(){
        var profiles=mock(StudentProfileRepository.class);var resumes=mock(LocalResumeReviewService.class);
        var service=new LocalInternshipAnalysisService(profiles,resumes);
        for(String invalid:Arrays.asList(null,""," \u00a0 ","Backend\nEngineer","SQL\000","x".repeat(101))){
            assertEquals(400,assertThrows(ResponseStatusException.class,()->service.analyze(EMAIL,new LocalInternshipAnalysisService.Request(invalid))).getStatusCode().value());
        }
        verifyNoInteractions(profiles,resumes);
    }
}

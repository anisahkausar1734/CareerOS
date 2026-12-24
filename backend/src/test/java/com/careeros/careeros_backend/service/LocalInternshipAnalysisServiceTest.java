package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import com.careeros.careeros_backend.model.User;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class LocalInternshipAnalysisServiceTest {
    @AfterEach void clear(){OwnerTestContext.clear();}
    @Test void selectedRoleDoesNotChangeProfileAndMissingResumeIsNotZero(){
        var profiles=mock(StudentProfileRepository.class);var resumes=mock(LocalResumeReviewService.class);
        String email="fictional@example.test";var profile=StudentProfile.builder().email(email).dreamRole("Backend Developer").skills(List.of("Python","SQL")).build();
        OwnerTestContext.bind(User.builder().id("fixture-account").email(email).isActive(true).authVersion(0L).build());
        when(profiles.findByEmailAndOwnerAccountId(email,null)).thenReturn(Optional.of(profile));var r=new LocalResumeReviewService.Review("RESUME_REQUIRED","Upload PDF","v1","AI/ML Engineer","Not provided",null,null,null,null,List.of(),List.of(),List.of(),List.of(),List.of(),List.of(),List.of(),null,null,null);
        when(resumes.reviewForRole(email,"AI/ML Engineer")).thenReturn(r);
        var service=new LocalInternshipAnalysisService(profiles,resumes);
        var result=service.analyze(email,new LocalInternshipAnalysisService.Request("AI engineer intern"));
        assertEquals("AI/ML Engineer",result.targetRole());assertEquals(21,result.declaredCoverage());assertNull(result.resumeTermCoverage());
        assertEquals("Backend Developer",profile.getDreamRole());verify(profiles,never()).save(any());verify(resumes).reviewForRole(email,"AI/ML Engineer");
    }
    @Test void invalidTargetNeverReadsAnyRecords(){
        var profiles=mock(StudentProfileRepository.class);var resumes=mock(LocalResumeReviewService.class);var service=new LocalInternshipAnalysisService(profiles,resumes);
        assertThrows(ResponseStatusException.class,()->service.analyze("fictional@example.test",new LocalInternshipAnalysisService.Request("")));
        assertThrows(ResponseStatusException.class,()->service.analyze("fictional@example.test",new LocalInternshipAnalysisService.Request("a".repeat(101))));
        verifyNoInteractions(profiles,resumes);
    }
}

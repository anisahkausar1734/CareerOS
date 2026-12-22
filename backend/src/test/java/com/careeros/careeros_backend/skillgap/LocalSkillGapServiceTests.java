package com.careeros.careeros_backend.skillgap;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.*;
import com.careeros.careeros_backend.service.LocalSkillGapService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
class LocalSkillGapServiceTests {
    private final StudentProfileRepository profiles=mock(StudentProfileRepository.class);
    private final SkillGapAnalysisRepository reports=mock(SkillGapAnalysisRepository.class);
    private final Map<String,StudentProfile> profileMap=new HashMap<>();
    private final Map<String,SkillGapAnalysis> saved=new HashMap<>();
    private final LocalSkillGapService service=new LocalSkillGapService(profiles,reports);
    @BeforeEach void fixtures(){
        when(profiles.findByEmail(anyString())).thenAnswer(i->Optional.ofNullable(profileMap.get(i.getArgument(0))));
        when(reports.findByEmail(anyString())).thenAnswer(i->Optional.ofNullable(saved.get(i.getArgument(0))));
        when(reports.save(any(SkillGapAnalysis.class))).thenAnswer(i->{SkillGapAnalysis row=i.getArgument(0);if(row.getId()==null)row.setId(UUID.randomUUID().toString());saved.put(row.getEmail(),row);return row;});
    }
    @Test void weightedRubricSmoke(){RoleRubricSmoke.main(new String[0]);}
    @Test void twoProfilesDifferentRolesAndPrivateSave(){
        profileMap.put("a@example.test",StudentProfile.builder().email("a@example.test").dreamRole("AI / ML Engineer").skills(List.of("Python"," python ","SQL","JavaScript","Machine Learning")).studentId("FAKE-001").build());
        profileMap.put("b@example.test",StudentProfile.builder().email("b@example.test").dreamRole("Backend Developer").skills(List.of("Java","SQL","Git","REST API","DSA","Testing","MySQL","Docker")).studentId("FAKE-002").build());
        // A previous AI-generated cache entry must not be trusted for this method.
        saved.put("a@example.test",SkillGapAnalysis.builder().id("old-a").email("a@example.test").skillMatchPercentage(60).profileHash("old").build());
        var a=service.get("a@example.test");var b=service.get("b@example.test");
        assertEquals(32,a.getSkillMatchPercentage()); assertEquals(79,b.getSkillMatchPercentage());
        assertFalse(a.getSaved());assertFalse(b.getSaved());assertFalse(a.getResumeConsidered());assertNull(a.getReadinessScore());assertEquals("Not estimated",a.getTimeToJobReady());
        assertEquals("Git",a.getLearningOrder().get(0).getSkill());assertEquals(4,b.getMissingSkills().size());
        verify(reports,never()).save(any());assertTrue(service.save("a@example.test").getSaved());
        assertEquals("old-a",saved.get("a@example.test").getId()); assertEquals(RoleSkillRubric.VERSION,saved.get("a@example.test").getRubricVersion());
        assertFalse(saved.containsKey("b@example.test"));assertTrue(service.get("a@example.test").getSaved());
        profileMap.get("a@example.test").setSkills(List.of("Python","SQL","Git"));
        assertFalse(service.get("a@example.test").getSaved());
        assertTrue(service.save("b@example.test").getSaved());assertNotEquals(saved.get("a@example.test").getId(),saved.get("b@example.test").getId());
        verify(profiles,never()).save(any()); // no fake readiness or completion mutation on read/save
    }
    @Test void missingUnsupportedAndEmptyProfilesDoNotGenerateOrSaveScores(){
        assertEquals("PROFILE_REQUIRED",service.get("missing@example.test").getAnalysisStatus());
        profileMap.put("unknown@example.test",StudentProfile.builder().email("unknown@example.test").dreamRole("Unmapped role").skills(List.of("Python")).build());
        var unknown=service.save("unknown@example.test");assertEquals("UNSUPPORTED_ROLE",unknown.getAnalysisStatus());assertNull(unknown.getSkillMatchPercentage());assertFalse(unknown.getSaved());
        profileMap.put("empty@example.test",StudentProfile.builder().email("empty@example.test").dreamRole("Software Engineer").skills(Arrays.asList(" ",null)).build());
        var noSkills=service.save("empty@example.test");assertEquals("SKILLS_REQUIRED",noSkills.getAnalysisStatus());assertNull(noSkills.getSkillMatchPercentage());
        profileMap.put("norole@example.test",StudentProfile.builder().email("norole@example.test").dreamRole(" ").skills(List.of("Java")).build());
        assertEquals("ROLE_REQUIRED",service.get("norole@example.test").getAnalysisStatus());
        assertTrue(saved.isEmpty());verify(reports,never()).save(any());
    }
}

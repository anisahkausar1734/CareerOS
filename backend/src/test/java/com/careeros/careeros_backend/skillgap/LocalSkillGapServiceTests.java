package com.careeros.careeros_backend.skillgap;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.*;
import com.careeros.careeros_backend.service.LocalSkillGapService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import com.careeros.careeros_backend.security.OwnerScope;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.web.server.ResponseStatusException;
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
    private final MongoTemplate mongo=mock(MongoTemplate.class);
    private final LocalSkillGapService service=new LocalSkillGapService(profiles,reports,mongo);
    @BeforeEach void fixtures(){
        when(profiles.findByEmailAndOwnerAccountId(anyString(),nullable(String.class))).thenAnswer(i->Optional.ofNullable(profileMap.get(i.getArgument(0))).filter(row->Objects.equals(row.getOwnerAccountId(),i.getArgument(1))));
        when(reports.findByEmailAndOwnerAccountId(anyString(),nullable(String.class))).thenAnswer(i->Optional.ofNullable(saved.get(i.getArgument(0))).filter(row->Objects.equals(row.getOwnerAccountId(),i.getArgument(1))));
        when(mongo.findAndReplace(any(Query.class),any(SkillGapAnalysis.class))).thenAnswer(i->{
            Query query=i.getArgument(0);SkillGapAnalysis row=i.getArgument(1);
            var q=query.getQueryObject();SkillGapAnalysis previous=saved.get(q.getString("email"));
            if(previous==null||!Objects.equals(previous.getId(),q.get("_id"))||!Objects.equals(previous.getOwnerAccountId(),q.get("ownerAccountId")))return null;
            assertTrue(q.containsKey("ownerAccountId"));assertNull(row.getId());
            row.setId(previous.getId());saved.put(row.getEmail(),row);return previous;
        });
        when(reports.insert(any(SkillGapAnalysis.class))).thenAnswer(i->{SkillGapAnalysis row=i.getArgument(0);if(saved.containsKey(row.getEmail()))throw new DuplicateKeyException("synthetic conflict");row.setId(UUID.randomUUID().toString());saved.put(row.getEmail(),row);return row;});
    }
    private void bind(String email,String id,boolean legacy){
        MockHttpServletRequest request=new MockHttpServletRequest();
        OwnerScope.bind(request,User.builder().id(id).email(email).isActive(true).authVersion(0L).ownershipSchema(legacy?null:OwnerScope.CURRENT_SCHEMA).build());
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
    private void legacy(String email){bind(email,"fixture:"+email,true);}
    @AfterEach void cleanup(){RequestContextHolder.resetRequestAttributes();}
    @Test void weightedRubricSmoke(){RoleRubricSmoke.main(new String[0]);}
    @Test void twoProfilesDifferentRolesAndPrivateSave(){
        profileMap.put("a@example.test",StudentProfile.builder().email("a@example.test").dreamRole("AI / ML Engineer").skills(List.of("Python"," python ","SQL","JavaScript","Machine Learning")).studentId("FAKE-001").build());
        profileMap.put("b@example.test",StudentProfile.builder().email("b@example.test").dreamRole("Backend Developer").skills(List.of("Java","SQL","Git","REST API","DSA","Testing","MySQL","Docker")).studentId("FAKE-002").build());
        // A previous AI-generated cache entry must not be trusted for this method.
        saved.put("a@example.test",SkillGapAnalysis.builder().id("old-a").email("a@example.test").skillMatchPercentage(60).profileHash("old").build());
        legacy("a@example.test");var a=service.get("a@example.test");legacy("b@example.test");var b=service.get("b@example.test");
        assertEquals(32,a.getSkillMatchPercentage()); assertEquals(79,b.getSkillMatchPercentage());
        assertFalse(a.getSaved());assertFalse(b.getSaved());assertFalse(a.getResumeConsidered());assertNull(a.getReadinessScore());assertEquals("Not estimated",a.getTimeToJobReady());
        assertEquals("Git",a.getLearningOrder().get(0).getSkill());assertEquals(4,b.getMissingSkills().size());
        verifyNoInteractions(mongo);verify(reports,never()).save(any());legacy("a@example.test");assertTrue(service.save("a@example.test").getSaved());
        assertEquals("old-a",saved.get("a@example.test").getId()); assertNull(saved.get("a@example.test").getOwnerAccountId(),"historic row stays unbound"); assertEquals(RoleSkillRubric.VERSION,saved.get("a@example.test").getRubricVersion());
        assertFalse(saved.containsKey("b@example.test"));assertTrue(service.get("a@example.test").getSaved());
        profileMap.get("a@example.test").setSkills(List.of("Python","SQL","Git"));
        assertFalse(service.get("a@example.test").getSaved());
        legacy("b@example.test");assertTrue(service.save("b@example.test").getSaved());assertEquals("fixture:b@example.test",saved.get("b@example.test").getOwnerAccountId());assertNotEquals(saved.get("a@example.test").getId(),saved.get("b@example.test").getId());
        verify(profiles,never()).save(any()); // no fake readiness or completion mutation on read/save
    }
    @Test void missingUnsupportedAndEmptyProfilesDoNotGenerateOrSaveScores(){
        legacy("missing@example.test");assertEquals("PROFILE_REQUIRED",service.get("missing@example.test").getAnalysisStatus());
        profileMap.put("unknown@example.test",StudentProfile.builder().email("unknown@example.test").dreamRole("Unmapped role").skills(List.of("Python")).build());
        legacy("unknown@example.test");var unknown=service.save("unknown@example.test");assertEquals("UNSUPPORTED_ROLE",unknown.getAnalysisStatus());assertNull(unknown.getSkillMatchPercentage());assertFalse(unknown.getSaved());
        profileMap.put("empty@example.test",StudentProfile.builder().email("empty@example.test").dreamRole("Software Engineer").skills(Arrays.asList(" ",null)).build());
        legacy("empty@example.test");var noSkills=service.save("empty@example.test");assertEquals("SKILLS_REQUIRED",noSkills.getAnalysisStatus());assertNull(noSkills.getSkillMatchPercentage());
        profileMap.put("norole@example.test",StudentProfile.builder().email("norole@example.test").dreamRole(" ").skills(List.of("Java")).build());
        legacy("norole@example.test");assertEquals("ROLE_REQUIRED",service.get("norole@example.test").getAnalysisStatus());
        assertTrue(saved.isEmpty());verify(reports,never()).save(any());
    }
    @Test void newIncarnationCannotInheritOrOverwriteStaleReportWithSameEmail(){
        String email="reused@example.test";
        bind(email,"new-id",false);
        profileMap.put(email,StudentProfile.builder().email(email).ownerAccountId("new-id").dreamRole("Backend Engineer").skills(List.of("Java")).build());
        SkillGapAnalysis historical=SkillGapAnalysis.builder().id("old-row").email(email).ownerAccountId("old-id").build();
        saved.put(email,historical);
        assertFalse(service.get(email).getSaved());
        var conflict=assertThrows(ResponseStatusException.class,()->service.save(email));
        assertEquals(409,conflict.getStatusCode().value());assertSame(historical,saved.get(email));
        verify(reports,never()).save(any());
        historical.setOwnerAccountId(null);
        assertThrows(ResponseStatusException.class,()->service.save(email));
        assertSame(historical,saved.get(email));assertNull(saved.get(email).getOwnerAccountId());verifyNoInteractions(mongo);
    }
    @Test void reportRemovedAfterReadIsNotRecreatedByAnUpdate(){
        String email="removed@example.test";
        bind(email,"owner-id",false);
        profileMap.put(email,StudentProfile.builder().email(email).ownerAccountId("owner-id").dreamRole("Backend Engineer").skills(List.of("Java")).build());
        saved.put(email,SkillGapAnalysis.builder().id("report-id").email(email).ownerAccountId("owner-id").build());
        when(mongo.findAndReplace(any(Query.class),any(SkillGapAnalysis.class))).thenAnswer(i->{saved.remove(email);return null;});
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.save(email)).getStatusCode().value());
        assertTrue(saved.isEmpty());
        verify(reports,never()).insert(any(SkillGapAnalysis.class));verify(reports,never()).save(any(SkillGapAnalysis.class));
    }
}

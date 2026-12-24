package com.careeros.careeros_backend.skillgap;

import com.careeros.careeros_backend.dto.SkillGapResponse;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.LocalRoadmapCompletionRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import com.careeros.careeros_backend.service.LocalRoadmapService;
import com.careeros.careeros_backend.service.LocalSkillGapService;
import org.junit.jupiter.api.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class LocalRoadmapOwnerTests {
    private static final String EMAIL="reused@example.test", ROLE="Backend Engineer";
    private final LocalSkillGapService gaps=mock(LocalSkillGapService.class);
    private final LocalRoadmapCompletionRepository rows=mock(LocalRoadmapCompletionRepository.class);
    private final Map<String,LocalRoadmapCompletion> saved=new HashMap<>();
    private final LocalRoadmapService svc=new LocalRoadmapService(gaps,rows);
    @BeforeEach void fixtures(){
        when(gaps.get(EMAIL)).thenReturn(SkillGapResponse.builder().analysisStatus("READY")
            .targetRole(ROLE).reportInputHash("synthetic").skillMatchPercentage(40)
            .foundationSkills(List.of("SQL")).advancedSkills(List.of()).recommendedProjects(List.of())
            .recommendedResources(List.of()).supportedRoles(List.of(ROLE)).build());
        when(rows.findByIdInAndEmailAndOwnerAccountId(anyCollection(),eq(EMAIL),nullable(String.class))).thenAnswer(i->{
            Collection<String> keys=i.getArgument(0);
            return saved.values().stream().filter(row->keys.contains(row.id())&&EMAIL.equals(row.email())&&Objects.equals(row.ownerAccountId(),i.getArgument(2))).toList();
        });
        when(rows.insert(any(LocalRoadmapCompletion.class))).thenAnswer(i->{
            LocalRoadmapCompletion row=i.getArgument(0);
            if(saved.putIfAbsent(row.id(),row)!=null)throw new DuplicateKeyException("synthetic conflict");
            return row;
        });
        when(rows.deleteByIdAndEmailAndOwnerAccountId(anyString(),eq(EMAIL),nullable(String.class))).thenAnswer(i->{
            LocalRoadmapCompletion row=saved.get(i.getArgument(0));
            if(row!=null&&EMAIL.equals(row.email())&&Objects.equals(row.ownerAccountId(),i.getArgument(2))){saved.remove(row.id());return 1L;}
            return 0L;
        });
    }
    private void bind(String id,boolean legacy){
        MockHttpServletRequest request=new MockHttpServletRequest();
        OwnerScope.bind(request,User.builder().id(id).email(EMAIL).isActive(true).authVersion(0L)
            .ownershipSchema(legacy?null:OwnerScope.CURRENT_SCHEMA).build());
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
    @AfterEach void cleanup(){RequestContextHolder.resetRequestAttributes();}
    private static String key(String... values)throws Exception{
        StringBuilder b=new StringBuilder();for(String v:values)b.append(v.length()).append(':').append(v);
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b.toString().getBytes(StandardCharsets.UTF_8)));
    }
    @Test void legacyProgressVisibleWithoutAdoptionButSameEmailNewAccountCannotReadOrDeleteIt()throws Exception{
        bind("old-id",true);
        var plan=svc.get(EMAIL);String milestone=plan.milestones().get(0).id();
        String legacy=key("local-roadmap-v1",EMAIL,ROLE,milestone);
        saved.put(legacy,new LocalRoadmapCompletion(legacy,EMAIL,ROLE,milestone));
        assertTrue(svc.get(EMAIL).milestones().get(0).completed());
        svc.update(EMAIL,new LocalRoadmapService.ProgressRequest(plan.planToken(),milestone,true));
        verify(rows,never()).insert(any(LocalRoadmapCompletion.class));
        assertNull(saved.get(legacy).ownerAccountId());
        bind("new-id",false);
        var newPlan=svc.get(EMAIL);
        assertFalse(newPlan.milestones().get(0).completed());assertNotEquals(plan.planToken(),newPlan.planToken());
        assertThrows(ResponseStatusException.class,()->svc.update(EMAIL,new LocalRoadmapService.ProgressRequest(plan.planToken(),milestone,true)));
        svc.update(EMAIL,new LocalRoadmapService.ProgressRequest(newPlan.planToken(),milestone,false));
        assertTrue(saved.containsKey(legacy));
        var current=svc.update(EMAIL,new LocalRoadmapService.ProgressRequest(newPlan.planToken(),milestone,true));
        assertTrue(current.milestones().get(0).completed());assertEquals(2,saved.size());
        assertTrue(saved.values().stream().anyMatch(row->"new-id".equals(row.ownerAccountId())));
        svc.update(EMAIL,new LocalRoadmapService.ProgressRequest(newPlan.planToken(),milestone,false));
        assertEquals(Set.of(legacy),saved.keySet());
    }
    @Test void legacyAccountCanUncheckLegacyProgressAndNoScopeFailsClosed()throws Exception{
        assertThrows(ResponseStatusException.class,()->svc.get(EMAIL));
        bind("old-id",true);var plan=svc.get(EMAIL);
        String milestone=plan.milestones().get(0).id(),id=key("local-roadmap-v1",EMAIL,ROLE,milestone);
        saved.put(id,new LocalRoadmapCompletion(id,EMAIL,ROLE,milestone));
        assertFalse(svc.update(EMAIL,new LocalRoadmapService.ProgressRequest(plan.planToken(),milestone,false)).milestones().get(0).completed());
        assertTrue(saved.isEmpty());
    }
}

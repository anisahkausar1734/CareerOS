package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.SkillGapResponse;
import com.careeros.careeros_backend.model.LocalRoadmapCompletion;
import com.careeros.careeros_backend.repository.LocalRoadmapCompletionRepository;
import lombok.RequiredArgsConstructor;
import com.careeros.careeros_backend.security.OwnerScope;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

@Service
@RequiredArgsConstructor
public class LocalRoadmapService {
    private static final String VERSION="local-roadmap-v1";
    private final LocalSkillGapService skillGaps;
    private final LocalRoadmapCompletionRepository completions;

    public record Milestone(String id, int phase, String category, String title, String description, boolean completed) {}
    public record Plan(String status, String message, String targetRole, String version, String planToken,
                       Integer skillCoverage, List<Milestone> milestones, Integer completionPercentage,
                       int completedCount, String nextAction, List<String> projects, List<String> resources,
                       List<String> supportedRoles) {}
    public record ProgressRequest(String planToken, String milestoneId, Boolean completed) {}

    public Plan get(String email) { return build(OwnerScope.require(email),skillGaps.get(email)); }
    public Plan update(String email,ProgressRequest request) {
        if(request==null || request.completed()==null || !hashInput(request.planToken()) || !hashInput(request.milestoneId()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Select a current milestone and completion status.");
        OwnerScope.Identity identity=OwnerScope.require(email);
        SkillGapResponse report=skillGaps.get(email);
        Plan plan=build(identity,report);
        if(!"READY".equals(plan.status()) || !Objects.equals(plan.planToken(),request.planToken()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Your profile or roadmap changed. Refresh your roadmap.");
        Milestone milestone=plan.milestones().stream().filter(m->m.id().equals(request.milestoneId())).findFirst()
            .orElseThrow(()->new ResponseStatusException(HttpStatus.BAD_REQUEST,"Milestone is not in your current roadmap."));
        String key=recordKey(identity,plan.targetRole(),milestone.id());
        if(request.completed()){
            if(!milestone.completed()){
                try { completions.insert(new LocalRoadmapCompletion(key,identity.email(),plan.targetRole(),milestone.id(),identity.accountId())); }
                catch(DuplicateKeyException race){
                    boolean own=completions.findByIdInAndEmailAndOwnerAccountId(List.of(key),identity.email(),identity.accountId())
                        .stream().anyMatch(row->valid(row,identity,plan.targetRole(),milestone.id(),false));
                    if(!own)throw new ResponseStatusException(HttpStatus.CONFLICT,"Milestone cannot be safely updated.");
                }
            }
        } else {
            completions.deleteByIdAndEmailAndOwnerAccountId(key,identity.email(),identity.accountId());
            if(identity.legacyUnboundAllowed())completions.deleteByIdAndEmailAndOwnerAccountId(legacyRecordKey(identity.email(),plan.targetRole(),milestone.id()),identity.email(),null);
        }
        return build(identity,report);
    }
    private Plan build(OwnerScope.Identity identity,SkillGapResponse r) {
        if(!"READY".equals(r.getAnalysisStatus()))
            return new Plan(r.getAnalysisStatus(),r.getScoreExplanation(),r.getTargetRole(),VERSION,null,null,List.of(),null,0,null,List.of(),List.of(),r.getSupportedRoles());
        List<Milestone> draft=new ArrayList<>();
        for(String skill:r.getFoundationSkills()) add(draft,"foundation",skill,"Practice "+skill,"Learn the fundamentals, implement a small example independently, and explain a mistake you fixed.");
        for(String skill:r.getAdvancedSkills()) add(draft,"specialization",skill,"Practice "+skill,"Apply this skill in a small task after practicing the foundations. Test and document your result.");
        List<String> projects=r.getRecommendedProjects();
        add(draft,"project","build","Build a role-relevant project","Choose one suggested project; define requirements, implement a working version, test it, and write a README explaining your decisions.");
        add(draft,"review","review","Review and demonstrate your work","Explain your project without relying on generated answers. Reproduce a bug fix, review your skill declarations and compare with actual internship descriptions.");
        List<String> keys=draft.stream().map(m->recordKey(identity,r.getTargetRole(),m.id())).toList();
        Set<String> milestones=draft.stream().map(Milestone::id).collect(java.util.stream.Collectors.toSet());
        Set<String> checked=new HashSet<>();
        completions.findByIdInAndEmailAndOwnerAccountId(keys,identity.email(),identity.accountId()).forEach(row->{
            if(milestones.contains(row.milestoneId())&&valid(row,identity,r.getTargetRole(),row.milestoneId(),false))checked.add(row.milestoneId());
        });
        if(identity.legacyUnboundAllowed()){
            List<String> legacyKeys=draft.stream().map(m->legacyRecordKey(identity.email(),r.getTargetRole(),m.id())).toList();
            completions.findByIdInAndEmailAndOwnerAccountId(legacyKeys,identity.email(),null).forEach(row->{
                if(milestones.contains(row.milestoneId())&&valid(row,identity,r.getTargetRole(),row.milestoneId(),true))checked.add(row.milestoneId());
            });
        }
        List<Milestone> steps=draft.stream().map(m->new Milestone(m.id(),m.phase(),m.category(),m.title(),m.description(),checked.contains(m.id()))).toList();
        int done=(int)steps.stream().filter(Milestone::completed).count();
        return new Plan("READY","Local learning plan based on your declared skills; completion is self-reported, not verified proficiency or job readiness.",r.getTargetRole(),VERSION,
            digest(VERSION,identity.accountId(),r.getReportInputHash()),r.getSkillMatchPercentage(),steps,(int)Math.round(100.0*done/steps.size()),done,
            steps.stream().filter(m->!m.completed()).map(Milestone::title).findFirst().orElse("All current milestones checked. Review your evidence and update your profile."),projects,r.getRecommendedResources(),r.getSupportedRoles());
    }
    private static void add(List<Milestone> milestones,String category,String stableLabel,String title,String description){
        milestones.add(new Milestone(digest(VERSION,category,stableLabel),milestones.size()+1,category,title,description,false));
    }
    private static String recordKey(OwnerScope.Identity identity,String role,String milestone){return digest(VERSION,"account",identity.accountId(),role,milestone);}
    private static String legacyRecordKey(String email,String role,String milestone){return digest(VERSION,email,role,milestone);}
    private static boolean valid(LocalRoadmapCompletion row,OwnerScope.Identity identity,String role,String milestone,boolean legacy){
        return identity.email().equals(row.email())&&role.equals(row.targetRole())&&milestone.equals(row.milestoneId())&&
            (legacy?identity.legacyUnboundAllowed()&&row.ownerAccountId()==null&&legacyRecordKey(identity.email(),role,milestone).equals(row.id()):
             identity.accountId().equals(row.ownerAccountId())&&recordKey(identity,role,milestone).equals(row.id()));
    }
    private static boolean hashInput(String value){return value!=null&&value.length()==64&&value.matches("[0-9a-f]{64}");}
    private static String digest(String... values) {
        StringBuilder s=new StringBuilder();
        for(String value:values)s.append(value.length()).append(':').append(value);
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.toString().getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException impossible){throw new IllegalStateException("Digest unavailable",impossible);}
    }
}

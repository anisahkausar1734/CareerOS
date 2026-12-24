package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.LearningStep;
import com.careeros.careeros_backend.dto.SkillGapResponse;
import com.careeros.careeros_backend.model.SkillGapAnalysis;
import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.repository.SkillGapAnalysisRepository;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric.Requirement;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import com.careeros.careeros_backend.security.OwnerScope;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Stream;

/** Account-scoped, local role coverage from declared skills. No resume access or external integrations. */
@Service
@RequiredArgsConstructor
public class LocalSkillGapService {
    private final StudentProfileRepository profiles;
    private final SkillGapAnalysisRepository reports;
    private final MongoTemplate mongo;

    public SkillGapResponse get(String email) { return analyze(email, false); }
    public SkillGapResponse save(String email) { return analyze(email, true); }

    private SkillGapResponse analyze(String email, boolean persist) {
        OwnerScope.Identity identity=OwnerScope.require(email);
        StudentProfile profile = OwnedStudentRecords.profile(profiles,email).orElse(null);
        if (profile == null) return unavailable("PROFILE_REQUIRED", "Complete your student profile before comparing skills.", "", List.of());
        String enteredRole = profile.getDreamRole() == null ? "" : profile.getDreamRole().strip();
        Map<String,String> entered=RoleSkillRubric.normalizeDeclared(profile.getSkills());
        List<String> current = List.copyOf(entered.values());
        if (enteredRole.isEmpty()) return unavailable("ROLE_REQUIRED", "Choose a target role in your profile first.", "", current);
        Optional<Role> found=RoleSkillRubric.resolve(enteredRole);
        if(found.isEmpty()) return unavailable("UNSUPPORTED_ROLE", "This version does not yet have a reviewed rubric for your target role. Choose a supported role or keep your current goal without a score.", enteredRole, current);
        Role role=found.get();
        if(entered.isEmpty()) return unavailable("SKILLS_REQUIRED", "Enter the technical skills you have practiced. No skills declared does not mean zero ability; a score has not been calculated.", role.label(), current);
        RoleSkillRubric.Coverage coverage=RoleSkillRubric.evaluate(role,profile.getSkills());
        Set<String> owned=coverage.canonical();
        List<Requirement> all=Stream.concat(role.foundation().stream(),role.later().stream()).toList();
        List<String> matched=coverage.matched();
        List<String> foundationGaps=coverage.foundationGaps();
        List<String> laterGaps=coverage.laterGaps();
        List<String> missing=Stream.concat(foundationGaps.stream(),laterGaps.stream()).toList();
        List<String> priority=missing.stream().limit(3).toList();
        int possible=coverage.possible(); int points=coverage.points(); int score=coverage.score();
        List<String> unmapped=coverage.unmapped();
        List<LearningStep> steps=new ArrayList<>();
        for(int i=0;i<missing.size();i++)steps.add(LearningStep.builder().step(i+1).skill(missing.get(i)).estimatedDuration("At your pace").build());
        String explanation=points+" of "+possible+" weighted points: each matched foundational requirement counts 2, and each matched specialization counts 1. Aliases count once per requirement. This measures declared coverage, not verified proficiency or hiring probability.";
        String fingerprint=fingerprint(role.label(),owned);
        SkillGapResponse response=SkillGapResponse.builder()
                .analysisStatus("READY").rubricVersion(RoleSkillRubric.VERSION).targetRole(role.label())
                .currentSkills(current).matchedSkills(matched).unmappedSkills(unmapped)
                .coreSkills(role.foundation().stream().map(Requirement::label).toList()).foundationSkills(foundationGaps).advancedSkills(laterGaps)
                .missingSkills(missing).prioritySkills(priority).focusNow(priority).skillMatchPercentage(score)
                .readinessScore(null).currentStage(stage(score)).timeToJobReady("Not estimated")
                .careerPosition("Self-reported role coverage, not an employability assessment.").scoreExplanation(explanation)
                .learningOrder(steps).resumeConsidered(false).supportedRoles(RoleSkillRubric.supportedRoles()).reportInputHash(fingerprint)
                .topInsights(List.of("Matched "+matched.size()+" of "+all.size()+" requirements in this learning rubric.",
                        missing.isEmpty()?"No stated gaps against this rubric. Demonstrate and test the skills in practice.":"Start with "+missing.get(0)+"; foundations come before later specialization.",
                        "A listed skill is not independently verified. Unlisted skills may still be known."))
                .employerExpectations(List.of("Practice the role's core requirements in a working project.","Explain your own technical decisions, testing and failure handling.","Compare this rubric with actual recent internship descriptions; employers vary."))
                .industryAdvice(List.of("Prioritize foundations over collecting technologies.","Track evidence of what you implement and can debug independently.","Revisit this report after updating practiced skills."))
                .commonMistakes(List.of("Treating a tool's suggestion as proof of proficiency.","Adding skills to a profile without being able to demonstrate them.","Treating this coverage score as a placement or job guarantee."))
                .recommendedProjects(role.projects())
                .recommendedResources(role.resources())
                .recommendedCertifications(List.of("Certificates are optional. If selecting one, verify its current syllabus, assessment, cost and relevance directly with the provider; prioritize a demonstrated project."))
                .saved(false).build();
        // GET compares the current profile only; never trusts a legacy AI-generated cached score.
        Optional<SkillGapAnalysis> existing=ownedReport(identity);
        if(persist){
            SkillGapAnalysis row=toRow(identity.email(),response);
            if(existing.isPresent()) updateExisting(row,existing.get());
            else {
                row.setOwnerAccountId(identity.accountId());
                try { reports.insert(row); }
                catch(DuplicateKeyException race){
                    SkillGapAnalysis concurrent=ownedReport(identity).orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,"A prior report cannot be safely updated."));
                    updateExisting(row,concurrent);
                }
            }
            response.setSaved(true);
            // Do not overwrite profile progress or readiness fields from this report; coverage is not readiness.
        } else response.setSaved(existing.filter(old->RoleSkillRubric.VERSION.equals(old.getRubricVersion())&&fingerprint.equals(old.getProfileHash())).isPresent());
        return response;
    }
    private Optional<SkillGapAnalysis> ownedReport(OwnerScope.Identity identity){
        Optional<SkillGapAnalysis> current=reports.findByEmailAndOwnerAccountId(identity.email(),identity.accountId())
            .filter(row->identity.email().equals(row.getEmail())&&identity.accountId().equals(row.getOwnerAccountId()));
        if(current.isPresent()||!identity.legacyUnboundAllowed())return current;
        return reports.findByEmailAndOwnerAccountId(identity.email(),null)
            .filter(row->identity.email().equals(row.getEmail())&&row.getOwnerAccountId()==null);
    }
    private void updateExisting(SkillGapAnalysis row,SkillGapAnalysis authorized){
        if(authorized.getId()==null)throw new ResponseStatusException(HttpStatus.CONFLICT,"The report cannot be safely updated.");
        // Exact observed record and owner; no upsert or silent adoption. The server retains _id.
        row.setId(null);
        row.setOwnerAccountId(authorized.getOwnerAccountId());
        if(mongo.findAndReplace(OwnedStudentRecords.exactRow(row.getEmail(),authorized.getId(),authorized.getOwnerAccountId()),row)==null)
            throw OwnedStudentRecords.conflict();
    }
    private static String stage(int score){return score<25?"Starting coverage":score<50?"Foundational coverage":score<75?"Developing coverage":score<90?"Strong coverage":"Broad coverage";}
    private static SkillGapResponse unavailable(String code,String message,String role,List<String> current){
        return SkillGapResponse.builder().analysisStatus(code).rubricVersion(RoleSkillRubric.VERSION).targetRole(role).currentSkills(current)
            .scoreExplanation(message).supportedRoles(RoleSkillRubric.supportedRoles()).resumeConsidered(false).saved(false)
            .skillMatchPercentage(null).readinessScore(null).currentStage("Not assessed").timeToJobReady("Not estimated")
            .matchedSkills(List.of()).unmappedSkills(List.of()).coreSkills(List.of()).foundationSkills(List.of()).advancedSkills(List.of()).missingSkills(List.of()).prioritySkills(List.of()).focusNow(List.of()).learningOrder(List.of()).topInsights(List.of()).employerExpectations(List.of()).industryAdvice(List.of()).commonMistakes(List.of()).recommendedProjects(List.of()).recommendedResources(List.of()).recommendedCertifications(List.of()).build();
    }
    private static String fingerprint(String role,Set<String> skills){
        StringBuilder input=new StringBuilder(); encode(input,RoleSkillRubric.VERSION);encode(input,role);
        skills.stream().sorted().forEach(s->encode(input,s));
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input.toString().getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException impossible){throw new IllegalStateException("Digest unavailable",impossible);}
    }
    private static void encode(StringBuilder b,String value){b.append(value.length()).append(':').append(value);}
    private static SkillGapAnalysis toRow(String email,SkillGapResponse r){return SkillGapAnalysis.builder().email(email).targetRole(r.getTargetRole()).currentSkills(r.getCurrentSkills()).skillMatchPercentage(r.getSkillMatchPercentage()).readinessScore(null).missingSkills(r.getMissingSkills()).prioritySkills(r.getPrioritySkills()).coreSkills(r.getCoreSkills()).foundationSkills(r.getFoundationSkills()).advancedSkills(r.getAdvancedSkills()).recommendedProjects(r.getRecommendedProjects()).recommendedCertifications(r.getRecommendedCertifications()).recommendedResources(r.getRecommendedResources()).careerPosition(r.getCareerPosition()).currentStage(r.getCurrentStage()).timeToJobReady(r.getTimeToJobReady()).learningOrder(r.getLearningOrder()).topInsights(r.getTopInsights()).focusNow(r.getFocusNow()).employerExpectations(r.getEmployerExpectations()).commonMistakes(r.getCommonMistakes()).industryAdvice(r.getIndustryAdvice()).resumeConsidered(false).profileHash(r.getReportInputHash()).rubricVersion(RoleSkillRubric.VERSION).generatedAt(LocalDateTime.now()).build();}
}

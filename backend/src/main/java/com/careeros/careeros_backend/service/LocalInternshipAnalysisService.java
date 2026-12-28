package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import java.util.stream.Stream;

/** Selected-role comparison, never a job listing or employer eligibility assessment. */
@Service
@RequiredArgsConstructor
public class LocalInternshipAnalysisService {
    private final StudentProfileRepository profiles;
    private final LocalResumeReviewService resumes;
    public record Request(String targetRole){}
    public record Result(String targetRole,String status,String message,Integer declaredCoverage,Integer resumeTermCoverage,
                         List<String> currentSkills,List<String> declaredMatched,List<String> declaredMissing,List<String> foundationGaps,
                         List<String> suggestedProjects,List<String> resources,LocalResumeReviewService.Review resumeReview,
                         List<String> supportedRoles,String version){}
    public Result analyze(String email,Request request){
        String input=request==null?null:request.targetRole();
        if(input==null||input.codePoints().allMatch(c->Character.isWhitespace(c)||Character.isSpaceChar(c))||input.length()>100||input.codePoints().anyMatch(Character::isISOControl))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter a role of 1–100 characters.");
        String chosen=input.strip();
        String lookup=chosen.replaceFirst("(?i)\\s+(?:intern|internship)$","").strip();
        Optional<RoleSkillRubric.Role> known=RoleSkillRubric.resolve(lookup);
        StudentProfile profile=OwnedStudentRecords.profile(profiles,email).orElse(null);
        Collection<String> skills=profile==null?List.of():profile.getSkills();
        List<String> entered=List.copyOf(RoleSkillRubric.normalizeDeclared(skills).values());
        String canonical=known.map(RoleSkillRubric.Role::label).orElse(chosen);
        // For unsupported roles still show current declared-vs-PDF evidence, with no guessed role rubric.
        LocalResumeReviewService.Review resume=resumes.reviewForRole(email,canonical);
        if(known.isEmpty())return new Result(chosen,"UNSUPPORTED_ROLE","No reviewed rubric for this role. Choose a supported role or compare existing declared terms with pasted requirements.",null,null,entered,List.of(),List.of(),List.of(),List.of(),List.of(),resume,RoleSkillRubric.supportedRoles(),RoleSkillRubric.VERSION);
        var role=known.get();
        var c=RoleSkillRubric.evaluate(role,skills);
        List<String> missing=Stream.concat(c.foundationGaps().stream(),c.laterGaps().stream()).toList();
        boolean hasSkills=!entered.isEmpty();
        return new Result(canonical,hasSkills?"READY":"SKILLS_REQUIRED",hasSkills?"Compare your declared skills and detected PDF terms independently. Neither measures proficiency, eligibility or hiring probability.":"No technical skills declared; a coverage score is not calculated. Add practiced skills to your profile.",hasSkills?c.score():null,
            "READY".equals(resume.status())?resume.roleCoverage():null,entered,hasSkills?c.matched():List.of(),hasSkills?missing:List.of(),hasSkills?c.foundationGaps():List.of(),role.projects(),role.resources(),resume,RoleSkillRubric.supportedRoles(),RoleSkillRubric.VERSION);
    }
}

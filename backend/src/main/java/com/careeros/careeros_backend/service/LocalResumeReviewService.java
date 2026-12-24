package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Resume;
import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.repository.ResumeRepository;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric.Requirement;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Local document review only. Never sends PDF contents to a provider, logs them, or stores derived scores. */
@Service
@RequiredArgsConstructor
public class LocalResumeReviewService {
    private static final String VERSION="local-resume-review-v1";
    private final ResumeRepository resumes;
    private final StudentProfileRepository profiles;

    public record Check(String title,boolean found,String guidance){}
    public record Review(String status,String message,String version,String targetRole,String academicStage,
                         LocalDateTime uploadedAt,Integer reviewScore,Integer roleCoverage,Integer profileCoverage,
                         List<Check> checklist,List<String> roleMentions,List<String> roleNotFound,
                         List<String> profileMentions,List<String> profileNotFound,List<String> strengths,
                         List<String> gaps,String summary,String narrative,String nextMilestone) {}
    public Review review(String email) { return reviewForRole(email,null); }
    /** Evaluate a chosen role without mutating the stored profile or cached review. */
    public Review reviewForRole(String email,String chosenRole) {
        Resume resume=OwnedStudentRecords.resume(resumes,email).orElse(null);
        StudentProfile profile=OwnedStudentRecords.profile(profiles,email).orElse(null);
        String role=chosenRole!=null?chosenRole:profile==null || profile.getDreamRole()==null?"":profile.getDreamRole().strip();
        String stage=profile==null || profile.getCurrentYear()==null?"Not provided":profile.getCurrentYear();
        if(resume==null||resume.getPdfBytes()==null)
            return unavailable("RESUME_REQUIRED","Upload a private text-based PDF to review your resume.",role,stage,null);
        String source=resume.getResumeText();
        if(source==null||source.isBlank()||source.codePoints().noneMatch(Character::isLetter))
            return unavailable("TEXT_UNAVAILABLE","No usable text was extracted. Upload a text-based PDF, not a scanned image; OCR is not enabled.",role,stage,resume.getUploadedAt());
        // Existing upload limits cap extracted text. Do not score a partial/legacy oversize record.
        if(source.length()>100000)
            return unavailable("TEXT_UNAVAILABLE","Extracted text exceeds the local review limit. Upload a shorter PDF.",role,stage,resume.getUploadedAt());
        String text=RoleSkillRubric.key(source);
        List<Check> checks=List.of(
            new Check("Contact email",Pattern.compile("[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}").matcher(text).find(),"Include a professional contact email."),
            new Check("Education heading",heading(source,"education|academic background|academics|qualifications"),"Add a clear Education heading."),
            new Check("Skills heading",heading(source,"technical skills|skills|technical competencies|technologies"),"Add a readable Technical Skills section."),
            new Check("Project or experience heading",heading(source,"projects|personal projects|academic projects|experience|work experience|internships|professional experience"),"Include a Projects or Experience heading."),
            new Check("Evidence/action wording",Pattern.compile("(?<![a-z])(?:built|developed|implemented|tested|designed|debugged|deployed|evaluated|measured|improved|optimized|automated)(?![a-z])").matcher(text).find(),"Use accurate action verbs to describe what you personally built or evaluated.")
        );
        int score=(int)checks.stream().filter(Check::found).count()*20;
        List<String> strengths=checks.stream().filter(Check::found).map(c->"Found: "+c.title()).toList();
        List<String> gaps=checks.stream().filter(c->!c.found()).map(Check::guidance).toList();
        Optional<RoleSkillRubric.Role> rubric=RoleSkillRubric.resolve(role);
        List<String> roleMentions=new ArrayList<>(),roleNotFound=new ArrayList<>();
        Integer roleCoverage=null;
        if(rubric.isPresent()){
            var r=rubric.get();List<Requirement> requirements=Stream.concat(r.foundation().stream(),r.later().stream()).toList();
            for(Requirement requirement:requirements){
                boolean match=requirement.accepted().stream().anyMatch(term->RoleSkillRubric.mentioned(text,term));
                (match?roleMentions:roleNotFound).add(requirement.label());
            }
            roleCoverage=percentage(roleMentions.size(),requirements.size());
            role=r.label();
        }
        Map<String,String> declared=RoleSkillRubric.normalizeDeclared(profile==null?null:profile.getSkills());
        List<String> profileMentions=new ArrayList<>(),profileNotFound=new ArrayList<>();
        declared.forEach((term,label)->(RoleSkillRubric.mentioned(text,term)?profileMentions:profileNotFound).add(label));
        Integer profileCoverage=declared.isEmpty()?null:percentage(profileMentions.size(),declared.size());
        String summary=checks.stream().filter(Check::found).count()+" of "+checks.size()+" document checklist items detected. Scores reflect text patterns, not a real ATS, a recruiter opinion, skill proficiency, or hiring probability.";
        String narrative="Review your extracted text and describe only skills you can demonstrate. Headings and action words can appear without substantive evidence; spelling, formatting, and synonyms may also cause missed matches.";
        String next=!gaps.isEmpty()?gaps.get(0):!profileNotFound.isEmpty()?"Check whether an unmentioned practiced skill belongs in your project evidence.":"Review project bullets for accurate outcomes, testing and your individual contribution.";
        return new Review("READY",summary,VERSION,role,stage,resume.getUploadedAt(),score,roleCoverage,profileCoverage,checks,
            roleMentions,roleNotFound,profileMentions,profileNotFound,strengths,gaps,summary,narrative,next);
    }
    private static int percentage(int found,int total){return (int)Math.round(100.0*found/total);}
    private static boolean heading(String source,String choices){
        return Pattern.compile("(?im)^\\s*(?:"+choices+")\\s*[:\\-–]?\\s*$").matcher(source).find();
    }
    private static Review unavailable(String status,String message,String role,String stage,LocalDateTime uploaded){
        return new Review(status,message,VERSION,role,stage,uploaded,null,null,null,List.of(),List.of(),List.of(),List.of(),List.of(),List.of(),List.of(),null,null,null);
    }
}

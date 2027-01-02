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
import java.util.stream.Stream;

/** Local document review only. Never sends PDF contents to a provider, logs them, or stores derived scores. */
@Service
@RequiredArgsConstructor
public class LocalResumeReviewService {
    private static final String VERSION="local-resume-review-v1";
    private final ResumeRepository resumes;
    private final StudentProfileRepository profiles;

    public record Check(String title,boolean found,String guidance){}
    public record EvidenceCheck(String id,String label,String status,String evidence,String action){}
    public record DocumentEvidence(Boolean hasPdf,Integer pageCount,Integer pagesWithUsableText,Integer extractedCharacters,Integer nonblankLines,
        Integer actionLineCount,Integer possibleResultLineCount,Integer repeatedLineCount,List<EvidenceCheck> checks){}
    public record CatalogTerm(String label,String status){}
    public record CatalogEvidence(String version,String coverage,List<CatalogTerm> terms){}
    public record Review(String status,String message,String version,String targetRole,String academicStage,
                         LocalDateTime uploadedAt,Integer reviewScore,Integer roleCoverage,Integer profileCoverage,
                         List<Check> checklist,List<String> roleMentions,List<String> roleNotFound,
                         List<String> profileMentions,List<String> profileNotFound,List<String> strengths,
                         List<String> gaps,String summary,String narrative,String nextMilestone,DocumentEvidence documentEvidence,String fileName,CatalogEvidence catalogEvidence,ResumeProjectSectionEvidence.Result projectEvidence) {
        public Review(String status,String message,String version,String targetRole,String academicStage,LocalDateTime uploadedAt,
                      Integer reviewScore,Integer roleCoverage,Integer profileCoverage,List<Check> checklist,List<String> roleMentions,
                      List<String> roleNotFound,List<String> profileMentions,List<String> profileNotFound,List<String> strengths,
                      List<String> gaps,String summary,String narrative,String nextMilestone,DocumentEvidence documentEvidence,String fileName,CatalogEvidence catalogEvidence){
            this(status,message,version,targetRole,academicStage,uploadedAt,reviewScore,roleCoverage,profileCoverage,checklist,
                roleMentions,roleNotFound,profileMentions,profileNotFound,strengths,gaps,summary,narrative,nextMilestone,documentEvidence,fileName,catalogEvidence,null);
        }
        public Review(String status,String message,String version,String targetRole,String academicStage,LocalDateTime uploadedAt,
                      Integer reviewScore,Integer roleCoverage,Integer profileCoverage,List<Check> checklist,List<String> roleMentions,
                      List<String> roleNotFound,List<String> profileMentions,List<String> profileNotFound,List<String> strengths,
                      List<String> gaps,String summary,String narrative,String nextMilestone,DocumentEvidence documentEvidence,String fileName){
            this(status,message,version,targetRole,academicStage,uploadedAt,reviewScore,roleCoverage,profileCoverage,checklist,
                roleMentions,roleNotFound,profileMentions,profileNotFound,strengths,gaps,summary,narrative,nextMilestone,documentEvidence,fileName,null);
        }
        public Review(String status,String message,String version,String targetRole,String academicStage,LocalDateTime uploadedAt,
                      Integer reviewScore,Integer roleCoverage,Integer profileCoverage,List<Check> checklist,List<String> roleMentions,
                      List<String> roleNotFound,List<String> profileMentions,List<String> profileNotFound,List<String> strengths,
                      List<String> gaps,String summary,String narrative,String nextMilestone,DocumentEvidence documentEvidence){
            this(status,message,version,targetRole,academicStage,uploadedAt,reviewScore,roleCoverage,profileCoverage,checklist,
                roleMentions,roleNotFound,profileMentions,profileNotFound,strengths,gaps,summary,narrative,nextMilestone,documentEvidence,null);
        }
        public Review(String status,String message,String version,String targetRole,String academicStage,LocalDateTime uploadedAt,
                      Integer reviewScore,Integer roleCoverage,Integer profileCoverage,List<Check> checklist,List<String> roleMentions,
                      List<String> roleNotFound,List<String> profileMentions,List<String> profileNotFound,List<String> strengths,
                      List<String> gaps,String summary,String narrative,String nextMilestone){
            this(status,message,version,targetRole,academicStage,uploadedAt,reviewScore,roleCoverage,profileCoverage,checklist,
                roleMentions,roleNotFound,profileMentions,profileNotFound,strengths,gaps,summary,narrative,nextMilestone,null);
        }
    }
    public Review review(String email) { return reviewForRole(email,null); }
    /** Evaluate a chosen role without mutating the stored profile or cached review. */
    public Review reviewForRole(String email,String chosenRole) {
        Resume resume=OwnedStudentRecords.resume(resumes,email).orElse(null);
        StudentProfile profile=OwnedStudentRecords.profile(profiles,email).orElse(null);
        String role=chosenRole!=null?chosenRole:profile==null || profile.getDreamRole()==null?"":profile.getDreamRole().strip();
        String stage=profile==null || profile.getCurrentYear()==null?"Not provided":profile.getCurrentYear();
        return reviewDocument(resume,profile,role,stage,true);
    }
    /** Pure document review: preview callers pass no profile and an ephemeral PDF row. */
    static Review reviewDocument(Resume resume,StudentProfile profile,String role,String stage) {return reviewDocument(resume,profile,role,stage,false);}
    static Review reviewDocument(Resume resume,StudentProfile profile,String role,String stage,boolean saved) {
        if(resume==null||resume.getPdfBytes()==null||resume.getPdfBytes().length==0)
            return unavailable("RESUME_REQUIRED","Upload a private text-based PDF to review your resume.",role,stage,null,ResumeDocumentEvidence.inspect(null),null);
        String source=resume.getResumeText();
        String fileName=saved?ResumeFileNames.safe(resume.getResumeFileName()):null;
        // Existing upload limits cap extracted text. Do not score a partial/legacy oversize record.
        if(source!=null&&source.length()>ResumeService.MAX_EXTRACTED_CHARS)
            return unavailable("TEXT_UNAVAILABLE","Extracted text exceeds the local review limit. Upload a shorter PDF.",role,stage,resume.getUploadedAt(),ResumeDocumentEvidence.inspect(resume),fileName);
        if(!ResumeService.usableText(source))
            return unavailable("TEXT_UNAVAILABLE","No usable text was extracted. Upload a text-based PDF, not a scanned image; OCR is not enabled.",role,stage,resume.getUploadedAt(),ResumeDocumentEvidence.inspect(resume),fileName);
        String text=RoleSkillRubric.key(source);
        DocumentEvidence evidence=ResumeDocumentEvidence.inspect(resume);
        // Keep the five legacy detection titles and count for older API consumers.
        // No optional pathway is a quality requirement and these are not a grade.
        List<Check> checks=List.of(
            new Check("Contact email",observed(evidence,"email"),"Check that a suitable contact email is readable."),
            new Check("Education heading",observed(evidence,"education"),"If applicable, organize your education or training under a clear heading."),
            new Check("Skills heading",observed(evidence,"skills"),"Make your genuine, relevant skills easy to find."),
            new Check("Project or experience heading",observedAny(evidence,List.of("projects","experience","internships","part_time_work","research","lab","thesis","publications","presentations","coursework","competitions","activities","volunteering","leadership","portfolio")),"Choose relevant evidence from your actual learning, work, research, activities or projects; no one section is compulsory."),
            new Check("Evidence/action wording",observed(evidence,"action_wording"),"If appropriate, use clear action wording about what you actually did.")
        );
        int score=(int)checks.stream().filter(Check::found).count()*20;
        List<String> strengths=checks.stream().filter(Check::found).map(c->"Detected text cue: "+c.title()).toList();
        // Optional experiences and action/measurement cues never become deductions
        // or required gaps. Unseen pages do not create definitive missing-content advice.
        List<String> gaps=new ArrayList<>();
        for(int i=0;i<3;i++)if("NOT_DETECTED".equals(status(evidence,List.of("email","education","skills").get(i))))gaps.add(checks.get(i).guidance());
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
        // One-letter terms (C, R) are ambiguous in free text. A clear alias can
        // count as a mention; otherwise do not misclassify them as missing.
        declared.forEach((term,label)->{
            if(RoleSkillRubric.mentioned(text,term))profileMentions.add(label);
            else if(term.length()>1)profileNotFound.add(label);
        });
        int assessedProfileTerms=profileMentions.size()+profileNotFound.size();
        Integer profileCoverage=assessedProfileTerms==0?null:percentage(profileMentions.size(),assessedProfileTerms);
        boolean partial=evidence.pageCount()!=null&&evidence.pagesWithUsableText()!=null&&evidence.pagesWithUsableText()<evidence.pageCount();
        String summary=checks.stream().filter(Check::found).count()+" of "+checks.size()+" legacy text cues detected in the available extracted text. This is a detection count, not a quality grade, ATS score, skill assessment or hiring probability. Optional sections are not required.";
        String narrative="Review uses available extracted text only. Headings, numbers and role terms are mentions, not verified qualifications, outcomes or proficiency. Relevant evidence may come from education, coursework, projects, research, labs, employment, volunteering or activities; only include truthful details."
            +(partial?" Some pages did not yield letter-containing text. Unseen content was not assessed.":evidence.pageCount()==null?" Page-level extraction metadata is unavailable for this older file.":"")
            +(assessedProfileTerms<declared.size()?" Ambiguous one-character profile terms without a clear text alias were not counted.":"");
        String next=partial?"Inspect pages without extracted text in the original PDF before drawing conclusions.":!gaps.isEmpty()?gaps.get(0):
            !profileNotFound.isEmpty()?"Check whether a practiced skill that was not detected belongs in your relevant evidence.":stageGuidance(stage);
        return new Review("READY",summary,VERSION,role,stage,resume.getUploadedAt(),score,roleCoverage,profileCoverage,checks,
            roleMentions,roleNotFound,profileMentions,profileNotFound,strengths,List.copyOf(gaps),summary,narrative,next,evidence,fileName,LiteralResumeEvidence.inspect(source,evidence),ResumeProjectSectionEvidence.inspect(source,evidence));
    }
    private static int percentage(int found,int total){return (int)Math.round(100.0*found/total);}
    private static String status(DocumentEvidence evidence,String id){
        return evidence.checks().stream().filter(c->id.equals(c.id())).findFirst().map(EvidenceCheck::status).orElse("NOT_ASSESSED");
    }
    private static boolean observed(DocumentEvidence evidence,String id){return "OBSERVED".equals(status(evidence,id));}
    private static boolean observedAny(DocumentEvidence evidence,List<String> ids){return ids.stream().anyMatch(id->observed(evidence,id));}
    private static String stageGuidance(String stage){
        String normalized=stage==null?"":stage.strip().toLowerCase(Locale.ROOT);
        return switch(normalized){
            case "1st year","first year","year 1" -> "Choose one real learning activity, coursework task, practical exercise or volunteer contribution you can explain. A beginner does not need an internship or publication.";
            case "2nd year","second year","year 2" -> "Choose relevant coursework, a project, lab or other actual experience and explain the method, your contribution and what you learned.";
            case "3rd year","third year","year 3","4th year","fourth year","final year","year 4" -> "Tailor relevant actual experiences to your direction. Make your individual contribution, method, results and supporting evidence clearer where available.";
            default -> "Choose experiences relevant to your purpose and explain what you actually did, the methods used and any genuine outcomes.";
        };
    }
    private static Review unavailable(String status,String message,String role,String stage,LocalDateTime uploaded,DocumentEvidence evidence,String fileName){
        return new Review(status,message,VERSION,role,stage,uploaded,null,null,null,List.of(),List.of(),List.of(),List.of(),List.of(),List.of(),List.of(),null,null,null,evidence,fileName,LiteralResumeEvidence.inspect(null,evidence),ResumeProjectSectionEvidence.inspect(null,evidence));
    }
}

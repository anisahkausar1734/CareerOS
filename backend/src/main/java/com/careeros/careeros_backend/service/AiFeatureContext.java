package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Application;
import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.repository.ResumeRepository;
import java.time.LocalDateTime;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static com.careeros.careeros_backend.service.AiCopilotProtocol.*;

/** Allowlisted factual context adapters; only explicit selected features.
 * No raw documents, company/name/notes/answers, links, IDs or provider calls. */
@Service @RequiredArgsConstructor
public class AiFeatureContext {
    private final StudentProfileRepository profiles;
    private final LocalRoadmapService roadmap;
    private final ApplicationService applications;
    private final InterviewPracticeService interviews;
    private final ResumeRepository resumes;
    private final ResumePortfolioService resumePortfolio;
    private final LocalPortfolioService portfolio;
    private final CareerProgressMetrics progress;
    Map<String,Object> build(OwnerScope.Identity owner,Input input){
        if(!input.includeFeatureContext())return Map.of();
        return switch(input.feature()){
            case COPILOT->Map.of("status","NOT_APPLICABLE");
            case SKILL_GAP->gap(profile(owner));
            case ROADMAP->roadmap(owner,profile(owner));
            case HOME->home(owner);
            case TRACKER->tracker(owner,input);
            case INTERVIEW->interview(owner,input);
            case RESUME_CENTER,RESUME_REFINEMENT->resume(owner,input);
            case PROJECT_INTELLIGENCE->project(owner,input);
            case PROGRESS->progress.aiContext(owner);
            case RESUME_CREATE,JOBS,INTERNSHIPS,OPPORTUNITY_ANALYZE,EXPLORER->throw invalid();
        };
    }
    private StudentProfile profile(OwnerScope.Identity owner){return OwnedStudentRecords.profile(profiles,owner.email()).orElse(null);}
    private static Optional<RoleSkillRubric.Role> role(StudentProfile p){
        return p==null||Boolean.TRUE.equals(p.getExploring())?Optional.empty():RoleSkillRubric.resolve(p.getDreamRole());
    }
    private static Map<String,Object> unavailable(){return Map.of("status","NOT_AVAILABLE");}
    static Map<String,Object> gap(StudentProfile p){
        var recognized=role(p);if(recognized.isEmpty()||RoleSkillRubric.normalizeDeclared(p.getSkills()).isEmpty())return unavailable();
        var r=recognized.get();var coverage=RoleSkillRubric.evaluate(r,p.getSkills());
        Map<String,Object> out=new LinkedHashMap<>();out.put("status","AVAILABLE");out.put("rubricVersion",RoleSkillRubric.VERSION);out.put("recognizedTargetRole",r.label());
        out.put("weightedDeclaredCoveragePercent",coverage.score());out.put("foundationGapCount",coverage.foundationGaps().size());out.put("laterGapCount",coverage.laterGaps().size());
        out.put("priorityReviewedRubricLabels",coverage.foundationGaps().stream().limit(6).toList());return out;
    }
    private Map<String,Object> roadmap(OwnerScope.Identity owner,StudentProfile p){
        var role=role(p);if(role.isEmpty())return unavailable();
        var plan=roadmap.get(owner.email());
        if(plan==null||!"READY".equals(plan.status())||!"local-roadmap-v1".equals(plan.version())||!role.get().label().equals(plan.targetRole())||plan.milestones()==null||plan.milestones().isEmpty()||plan.milestones().size()>50)return unavailable();
        int completed=(int)plan.milestones().stream().filter(Objects::nonNull).filter(LocalRoadmapService.Milestone::completed).count();
        if(plan.milestones().stream().anyMatch(Objects::isNull)||completed!=plan.completedCount())return unavailable();
        return Map.of("status","AVAILABLE","recognizedTargetRole",role.get().label(),"planVersion",plan.version(),"recordedCompletedMilestones",completed,"currentMilestoneCount",plan.milestones().size());
    }
    private Map<String,Object> home(OwnerScope.Identity owner){
        Map<String,Object> out=new LinkedHashMap<>();out.put("status","AVAILABLE");out.put("applicationSummary",aggregate(applications.getApplications(owner.email())));
        out.put("roadmapSummary",roadmap(owner,profile(owner)));return out;
    }
    private Map<String,Object> tracker(OwnerScope.Identity owner,Input input){
        if(input.referenceId()==null)throw invalid();
        Application row=applications.owned(owner,input.referenceId());
        if(ApplicationLifecycle.revision(row)!=input.referenceRevision())throw changed();
        Map<String,Object> out=new LinkedHashMap<>();out.put("status","AVAILABLE");out.put("scope","SELECTED_APPLICATION");
        if(row.getStatus()!=null&&ApplicationLifecycle.STATUSES.contains(row.getStatus()))out.put("recordedCurrentStatus",row.getStatus());
        if(row.getOpportunityType()!=null&&ApplicationLifecycle.TYPES.contains(row.getOpportunityType()))out.put("recordedOpportunityType",row.getOpportunityType());
        if(row.getPriority()!=null&&ApplicationLifecycle.PRIORITIES.contains(row.getPriority()))out.put("recordedPriority",row.getPriority());
        if(row.getArchived()!=null)out.put("recordedArchived",row.getArchived());
        out.put("deadlineRecorded",row.getDeadline()!=null);
        if(row.getTasks()!=null&&row.getTasks().size()<=ApplicationLifecycle.MAX_TASKS&&row.getTasks().stream().allMatch(t->t!=null&&t.completed()!=null)){
            out.put("recordedTaskCount",row.getTasks().size());out.put("recordedCompletedTaskCount",row.getTasks().stream().filter(t->Boolean.TRUE.equals(t.completed())).count());
        }
        if(row.getRounds()!=null&&row.getRounds().size()<=ApplicationLifecycle.MAX_ROUNDS&&row.getRounds().stream().allMatch(r->r!=null&&r.status()!=null&&ApplicationLifecycle.ROUND_STATUSES.contains(r.status())))out.put("recordedRoundCount",row.getRounds().size());
        return out;
    }
    static Map<String,Object> aggregate(List<Application> rows){
        if(rows==null||rows.size()>500||rows.stream().anyMatch(Objects::isNull))return unavailable();
        Map<String,Integer> statuses=new TreeMap<>();int archived=0,unrecognized=0;
        for(Application row:rows){
            if(Boolean.TRUE.equals(row.getArchived()))archived++;
            String status=row.getStatus();if(status!=null&&ApplicationLifecycle.STATUSES.contains(status))statuses.merge(status,1,Integer::sum);else unrecognized++;
        }
        Map<String,Object> out=new LinkedHashMap<>();out.put("status","AVAILABLE");out.put("scope","OWN_TRACKER_AGGREGATE");out.put("recordedApplications",rows.size());
        out.put("recordedArchived",archived);out.put("currentStatusCounts",statuses);out.put("unrecognizedStatusCount",unrecognized);return out;
    }
    private Map<String,Object> interview(OwnerScope.Identity owner,Input input){
        if(input.referenceId()==null)throw invalid();
        var row=interviews.get(owner.email(),input.referenceId());
        if(row.revision()!=input.referenceRevision())throw changed();
        if(!summaryValid(row.summary())||row.mode()==null||row.status()==null||!Set.of("GUIDED","SIMULATION").contains(row.mode())||!Set.of("IN_PROGRESS","COMPLETED").contains(row.status()))return unavailable();
        var s=row.summary();Map<String,Object> out=new LinkedHashMap<>();out.put("status","AVAILABLE");out.put("scope","SELECTED_PRACTICE_SESSION");out.put("practiceMode",row.mode());out.put("recordedSessionStatus",row.status());
        out.put("authoredQuestionCount",s.total());out.put("recordedAnswered",s.answered());out.put("recordedSkipped",s.skipped());out.put("recordedUnanswered",s.unanswered());out.put("recordedWrittenAnswers",s.writtenAnswered());out.put("recordedWrittenSelfReviews",s.selfReviewed());
        out.put("authoredObjectiveAnswered",s.objectiveAnswered());
        if("interview-practice-v1".equals(row.bankVersion())&&s.objectiveCorrect()!=null&&("GUIDED".equals(row.mode())||"COMPLETED".equals(row.status())))out.put("authoredObjectiveCorrect",s.objectiveCorrect());
        return out;
    }
    private static boolean summaryValid(InterviewPracticeState.Summary s){
        return s!=null&&s.total()>=1&&s.total()<=20&&s.answered()>=0&&s.skipped()>=0&&s.unanswered()>=0&&s.answered()+s.skipped()+s.unanswered()==s.total()&&
            s.objectiveAnswered()>=0&&s.writtenAnswered()>=0&&s.objectiveAnswered()+s.writtenAnswered()==s.answered()&&s.selfReviewed()>=0&&s.selfReviewed()<=s.writtenAnswered()&&
            (s.objectiveCorrect()==null||s.objectiveCorrect()>=0&&s.objectiveCorrect()<=s.objectiveAnswered());
    }
    private static final Set<String> RESUME_CHECKS=Set.of("usable_text","education","degree","institution","education_dates","graduation","skills","projects","experience","internships","part_time_work","research","lab","thesis","publications","presentations","certifications","achievements","competitions","activities","volunteering","leadership","coursework","languages","portfolio","action_wording","result_wording","repeated_lines");
    private static final Set<String> CHECK_STATUSES=Set.of("OBSERVED","NOT_DETECTED","NOT_ASSESSED");
    private Map<String,Object> resume(OwnerScope.Identity owner,Input input){
        LocalDateTime version=LocalDateTime.parse(input.referenceVersion());
        LocalResumeReviewService.Review review;
        if("PRIMARY".equals(input.referenceId())){
            var row=OwnedStudentRecords.resume(resumes,owner.email()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Private resume not found."));
            if(!version.equals(row.getUploadedAt()))throw changed();
            review=LocalResumeReviewService.reviewDocument(row,null,"","Not provided",false);
        }else review=resumePortfolio.neutralAiReview(owner.email(),input.referenceId(),version);
        if(review==null||!version.equals(review.uploadedAt())||!Set.of("READY","TEXT_UNAVAILABLE").contains(review.status()))return unavailable();
        var doc=review.documentEvidence();
        if(doc==null||!Boolean.TRUE.equals(doc.hasPdf()))return unavailable();
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("status","AVAILABLE");out.put("scope","SELECTED_SAVED_RESUME");out.put("documentReviewStatus",review.status());
        if(doc.pageCount()!=null&&doc.pageCount()>0&&doc.pageCount()<=10&&doc.pagesWithUsableText()!=null&&doc.pagesWithUsableText()>=0&&doc.pagesWithUsableText()<=doc.pageCount()){
            out.put("recordedPageCount",doc.pageCount());out.put("pagesWithUsableText",doc.pagesWithUsableText());
        }
        if(doc.checks()!=null&&doc.checks().size()<=50){
            Map<String,String> checks=new TreeMap<>();
            for(var c:doc.checks())if(c!=null&&RESUME_CHECKS.contains(c.id())&&CHECK_STATUSES.contains(c.status()))checks.put(c.id(),c.status());
            out.put("localTextCueStatuses",checks);
        }
        // Explicitly not providing resume text, names, file names, contact cues,
        // actual numeric grades/results, profile data or legacy score.
        return out;
    }
    private Map<String,Object> project(OwnerScope.Identity owner,Input input){
        var row=portfolio.get(owner.email(),input.referenceId());
        if(row==null||!input.referenceId().equals(row.id())||!LocalDateTime.parse(input.referenceVersion()).equals(row.updatedAt()))throw changed();
        Map<String,Object> out=new LinkedHashMap<>();out.put("status","AVAILABLE");out.put("scope","SELECTED_SAVED_PROJECT");
        if(row.status()!=null&&Set.of("PLANNED","IN_PROGRESS","COMPLETED","ARCHIVED","UNSPECIFIED").contains(row.status()))out.put("recordedProjectStatus",row.status());
        if(row.techStack()!=null&&row.techStack().size()<=30){
            var known=row.techStack().stream().filter(RoleSkillRubric::isKnownSkill).map(RoleSkillRubric::canonicalSkill).distinct().sorted().toList();
            out.put("recognizedDeclaredTechnologyCount",known.size());
            out.put("selfReportedRecognizedTechnologyLabels",known.stream().limit(12).toList());
        }
        if(row.completedImprovements()!=null&&row.completedImprovements().size()<=8)out.put("recordedImprovementChecks",row.completedImprovements().stream().filter(Set.of("contribution","readme","tests","architecture","deployment","outcome","quality","security")::contains).distinct().count());
        var saved=row.publicEvidence();out.put("savedPublicEvidenceAvailable",saved!=null);
        if(saved!=null){
            // Timestamp/commit identity is local-only. No repository URL, code,
            // README, paths or unreviewed provider text in outgoing context.
            var a=saved.archiveCoverage();
            out.put("_localSnapshot",sha(Objects.toString(saved.fetchedAt(),"")+"\n"+(a==null?"":Objects.toString(a.commitSha(),""))));
            var c=a==null?null:a.scopeCoverage();
            if(c!=null&&c.candidateSourceFiles()!=null&&c.inspectedUniqueFiles()!=null&&c.candidateSourceFiles()>=0&&c.inspectedUniqueFiles()>=0&&c.inspectedUniqueFiles()<=c.candidateSourceFiles()&&c.inspectedUniqueFiles()<=300){
                out.put("savedArchiveCandidateFiles",c.candidateSourceFiles());out.put("savedArchiveInspectedUniqueFiles",c.inspectedUniqueFiles());
            }
        }
        return out;
    }
    static ResponseStatusException changed(){return new ResponseStatusException(HttpStatus.CONFLICT,"Selected context changed. Refresh the record and review a new external-processing preview.");}
}

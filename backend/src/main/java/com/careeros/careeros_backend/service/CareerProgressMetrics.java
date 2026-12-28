package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.*;
import tools.jackson.databind.json.JsonMapper;

/** Current owner-local aggregate. No raw source record, employer judgment,
 * proficiency score, historical inference or provider request. */
@Service @RequiredArgsConstructor
public class CareerProgressMetrics {
    public static final String VERSION="career-progress-v1";
    public static final Set<String> PURPOSES=Set.of("GENERAL","INDUSTRY_INTERNSHIP","RESEARCH_INTERNSHIP","CAMPUS_PLACEMENT","GRADUATE_JOB","HIGHER_STUDIES","OTHER");
    static final Set<String> GOALS=Set.of("EXPLORE_CAREERS","LEARN_SKILLS","BUILD_PROJECTS","FIND_INTERNSHIP","PREPARE_PLACEMENTS","HIGHER_STUDIES","NOT_SURE");
    static final Set<String> STAGES=Set.of("First year","Second year","Third year","Final year","Graduate");
    static final Set<String> ROLE_STATUSES=Set.of("SUPPORTED","EXPLORING","UNSUPPORTED","NOT_RECORDED","UNAVAILABLE");
    static final List<String> KEYS=List.of("recordedSkills","roleMatchedRequirements","roleTotalRequirements","roadmapChecked","roadmapTotal",
        "resumesSaved","resumesTextAvailable","projectsRecorded","projectsMarkedCompleted","projectsReviewed","projectImprovementChecks",
        "interviewSessionsRecorded","interviewSessionsCompleted","interviewObjectiveAnswered","interviewWrittenSelfReviewed",
        "applicationsTracked","applicationsCurrentlyApplied","applicationsCurrentlyInterview","applicationsCurrentlyOffer","applicationsCurrentlyAccepted","applicationsRecordedApplied","applicationsWithRecordedDate",
        "guidedPlansSaved","guidedTasksTotal","guidedTasksCompleted");
    private static final Set<String> CHECKS=Set.of("contribution","readme","tests","architecture","deployment","outcome","quality","security");
    private static final JsonMapper JSON=JsonMapper.builder().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY).enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    private final StudentProfileRepository profiles;
    private final LocalRoadmapService roadmap;
    private final LocalResumeReviewService resume;
    private final ResumePortfolioService resumePortfolio;
    private final LocalPortfolioService projects;
    private final InterviewPracticeService interviews;
    private final ApplicationService applications;
    private final GuidedPlanService guided;
    public record Context(String academicStage,String roleStatus,String recognizedRole,String goal,String purpose,String rubricVersion){}
    public record Observation(String observedAt,String definitionVersion,Context context,Map<String,Integer> metrics,String comparisonKey,String roadmapKey){}
    static ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a supported progress reporting purpose.");}
    static ResponseStatusException inconsistent(){return new ResponseStatusException(HttpStatus.CONFLICT,"Saved progress observation could not be validated.");}
    static String purpose(String value){if(value==null||!PURPOSES.contains(value))throw invalid();return value;}
    static String stage(String value){
        return switch(RoleSkillRubric.key(value)){
            case "1","1st","1st year","first","first year","year 1"->"First year";
            case "2","2nd","2nd year","second","second year","year 2"->"Second year";
            case "3","3rd","3rd year","third","third year","year 3"->"Third year";
            case "4","4th","4th year","fourth","fourth year","final","final year","year 4"->"Final year";
            case "graduate","graduated"->"Graduate";default->null;
        };
    }
    static String compareKey(Context context){
        if(context==null||Set.of("UNSUPPORTED","UNAVAILABLE").contains(context.roleStatus()))return null;
        return AiCopilotProtocol.sha(VERSION+"\n"+JSON.writeValueAsString(context));
    }
    private static void bounded(boolean value){if(!value)throw new IllegalArgumentException();}
    private static Map<String,Integer> blank(){Map<String,Integer> out=new LinkedHashMap<>();KEYS.forEach(k->out.put(k,null));return out;}
    Observation current(OwnerScope.Identity owner,String requestedPurpose){
        String purpose=purpose(requestedPurpose);Map<String,Integer> out=blank();
        Context context=new Context(null,"UNAVAILABLE",null,null,purpose,null);
        try{
            StudentProfile p=OwnedStudentRecords.profile(profiles,owner.email()).orElse(null);
            if(p==null)context=new Context(null,"NOT_RECORDED",null,null,purpose,null);
            else{
                String roleStatus="NOT_RECORDED";String roleLabel=null;var role=Optional.<RoleSkillRubric.Role>empty();
                if(Boolean.TRUE.equals(p.getExploring()))roleStatus="EXPLORING";
                else if(p.getDreamRole()!=null&&!p.getDreamRole().isBlank()){
                    bounded(p.getDreamRole().length()<=300);
                    role=RoleSkillRubric.resolve(p.getDreamRole());roleStatus=role.isPresent()?"SUPPORTED":"UNSUPPORTED";
                    roleLabel=role.map(RoleSkillRubric.Role::label).orElse(null);
                }
                context=new Context(stage(p.getCurrentYear()),roleStatus,roleLabel,p.getNextGoal()!=null&&GOALS.contains(p.getNextGoal())?p.getNextGoal():null,purpose,role.isPresent()?RoleSkillRubric.VERSION:null);
                if(p.getSkills()==null||p.getSkills().size()<=100&&p.getSkills().stream().allMatch(x->x==null||x.length()<=300)){
                    var declared=RoleSkillRubric.normalizeDeclared(p.getSkills());out.put("recordedSkills",declared.size());
                    if(role.isPresent()&&!declared.isEmpty()){
                        var r=role.get();var coverage=RoleSkillRubric.evaluate(r,p.getSkills());int total=r.foundation().size()+r.later().size();
                        if(total>0&&coverage.matched().size()<=total){out.put("roleMatchedRequirements",coverage.matched().size());out.put("roleTotalRequirements",total);}
                    }
                }
            }
        }catch(RuntimeException unavailable){/* unknown profile-derived values stay null */}
        String roadKey=null;
        if("SUPPORTED".equals(context.roleStatus()))try{
            var plan=roadmap.get(owner.email());
            if(plan!=null&&"READY".equals(plan.status())&&"local-roadmap-v1".equals(plan.version())&&context.recognizedRole().equals(plan.targetRole())&&plan.milestones()!=null&&!plan.milestones().isEmpty()&&plan.milestones().size()<=50){
                var ids=plan.milestones().stream().map(LocalRoadmapService.Milestone::id).toList();
                int checked=(int)plan.milestones().stream().filter(LocalRoadmapService.Milestone::completed).count();
                if(ids.stream().allMatch(x->x!=null&&x.matches("[a-f0-9]{64}"))&&ids.stream().distinct().count()==ids.size()&&checked==plan.completedCount()){
                    roadKey=AiCopilotProtocol.sha("roadmap-set-v1\n"+plan.version()+"\n"+context.recognizedRole()+"\n"+JSON.writeValueAsString(ids.stream().sorted().toList()));
                    out.put("roadmapChecked",checked);out.put("roadmapTotal",ids.size());
                }
            }
        }catch(RuntimeException unavailable){}
        try{
            var primary=resume.review(owner.email());var extra=resumePortfolio.list(owner.email());
            bounded(primary!=null&&primary.documentEvidence()!=null&&primary.documentEvidence().hasPdf()!=null&&extra!=null&&extra.size()<=3&&extra.stream().noneMatch(Objects::isNull));
            int saved=(Boolean.TRUE.equals(primary.documentEvidence().hasPdf())?1:0)+extra.size();
            out.put("resumesSaved",saved);
            // Count available text metadata only; no legacy scores or inferred improvement.
            if(Set.of("READY","RESUME_REQUIRED","TEXT_UNAVAILABLE").contains(primary.status())){
                int text=("READY".equals(primary.status())&&Boolean.TRUE.equals(primary.documentEvidence().hasPdf())?1:0)+(int)extra.stream().filter(ResumePortfolioService.Metadata::textAvailable).count();
                if(text<=saved)out.put("resumesTextAvailable",text);
            }
        }catch(RuntimeException unavailable){}
        try{
            var rows=projects.list(owner.email());bounded(rows!=null&&rows.size()<=500&&rows.stream().noneMatch(Objects::isNull));
            out.put("projectsRecorded",rows.size());out.put("projectsMarkedCompleted",(int)rows.stream().filter(x->"COMPLETED".equals(x.status())).count());
            out.put("projectsReviewed",(int)rows.stream().filter(x->x.publicEvidence()!=null).count());
            int checked=0;for(var row:rows){if(row.completedImprovements()!=null){bounded(row.completedImprovements().size()<=8);checked+=(int)row.completedImprovements().stream().filter(Objects::nonNull).filter(CHECKS::contains).distinct().count();}}
            out.put("projectImprovementChecks",checked);
        }catch(RuntimeException unavailable){}
        try{
            var rows=interviews.list(owner.email());bounded(rows!=null&&rows.size()<=12&&rows.stream().noneMatch(Objects::isNull));
            out.put("interviewSessionsRecorded",rows.size());out.put("interviewSessionsCompleted",(int)rows.stream().filter(x->"COMPLETED".equals(x.status())).count());
            int objective=0,selfReviewed=0;
            for(var row:rows){var s=row.summary();bounded(s!=null&&s.total()>=1&&s.total()<=20&&s.objectiveAnswered()>=0&&s.writtenAnswered()>=0&&s.answered()==s.objectiveAnswered()+s.writtenAnswered()&&s.answered()<=s.total()&&s.selfReviewed()>=0&&s.selfReviewed()<=s.writtenAnswered());objective+=s.objectiveAnswered();selfReviewed+=s.selfReviewed();}
            out.put("interviewObjectiveAnswered",objective);out.put("interviewWrittenSelfReviewed",selfReviewed);
        }catch(RuntimeException unavailable){}
        try{
            var rows=applications.getApplications(owner.email());bounded(rows!=null&&rows.size()<=500&&rows.stream().noneMatch(Objects::isNull));
            out.put("applicationsTracked",rows.size());out.put("applicationsWithRecordedDate",(int)rows.stream().filter(x->x.getApplicationDate()!=null).count());out.put("applicationsCurrentlyApplied",(int)rows.stream().filter(x->"APPLIED".equals(x.getStatus())).count());
            out.put("applicationsCurrentlyInterview",(int)rows.stream().filter(x->"INTERVIEW".equals(x.getStatus())||"INTERVIEW_IN_PROGRESS".equals(x.getStatus())).count());
            out.put("applicationsCurrentlyOffer",(int)rows.stream().filter(x->"OFFER".equals(x.getStatus())).count());
            out.put("applicationsCurrentlyAccepted",(int)rows.stream().filter(x->"ACCEPTED".equals(x.getStatus())).count());
            int ever=0;for(var row:rows){var history=row.getStatusHistory();bounded(history==null||history.size()<=100);
                if("APPLIED".equals(row.getStatus())||history!=null&&history.stream().anyMatch(t->t!=null&&"APPLIED".equals(t.to())&&t.at()!=null))ever++;}
            out.put("applicationsRecordedApplied",ever);
        }catch(RuntimeException unavailable){}
        try{var counts=guided.progressCounts(owner);if(counts!=null){
            out.put("guidedPlansSaved",counts.plans());out.put("guidedTasksTotal",counts.tasks());out.put("guidedTasksCompleted",counts.completed());
        }}catch(RuntimeException unavailable){}
        return new Observation(Instant.now().truncatedTo(ChronoUnit.MILLIS).toString(),VERSION,context,Collections.unmodifiableMap(out),compareKey(context),roadKey);
    }
    static boolean comparable(Observation a,Observation b,String metric){
        return a!=null&&b!=null&&KEYS.contains(metric)&&VERSION.equals(a.definitionVersion())&&VERSION.equals(b.definitionVersion())&&a.comparisonKey()!=null&&a.comparisonKey().equals(b.comparisonKey())&&a.metrics().get(metric)!=null&&b.metrics().get(metric)!=null&&
            (!metric.startsWith("roadmap")||a.roadmapKey()!=null&&a.roadmapKey().equals(b.roadmapKey()));
    }
    static String encode(Observation o){
        validate(o);return JSON.writeValueAsString(o);
    }
    static Observation decode(String raw){
        try{
            if(raw==null||raw.length()>8192)throw inconsistent();
            JsonNode node=JSON.readTree(raw);
            if(node==null||!node.isObject()||!new HashSet<>(node.propertyNames()).equals(Set.of("observedAt","definitionVersion","context","metrics","comparisonKey","roadmapKey")))throw inconsistent();
            var context=node.get("context");var metrics=node.get("metrics");
            if(!context.isObject()||!new HashSet<>(context.propertyNames()).equals(Set.of("academicStage","roleStatus","recognizedRole","goal","purpose","rubricVersion"))||!metrics.isObject()||!new HashSet<>(metrics.propertyNames()).equals(new HashSet<>(KEYS)))throw inconsistent();
            for(String k:KEYS){var v=metrics.get(k);if(!v.isNull()&&(!v.isIntegralNumber()||!v.canConvertToInt()))throw inconsistent();}
            for(String k:context.propertyNames())if(!context.get(k).isNull()&&!context.get(k).isTextual())throw inconsistent();
            for(String k:List.of("observedAt","definitionVersion","comparisonKey","roadmapKey"))if(!node.get(k).isNull()&&!node.get(k).isTextual())throw inconsistent();
            var o=JSON.readValue(raw,Observation.class);validate(o);if(!raw.equals(encode(o)))throw inconsistent();return o;
        }catch(RuntimeException malformed){throw inconsistent();}
    }
    private static void validate(Observation o){
        if(o==null||!VERSION.equals(o.definitionVersion())||o.context()==null||o.metrics()==null||!o.metrics().keySet().equals(new HashSet<>(KEYS))||o.metrics().values().stream().anyMatch(v->v!=null&&(v<0||v>10000)))throw inconsistent();
        Context c=o.context();if(c.roleStatus()==null||!ROLE_STATUSES.contains(c.roleStatus())||c.purpose()==null||!PURPOSES.contains(c.purpose())||c.academicStage()!=null&&!STAGES.contains(c.academicStage())||c.goal()!=null&&!GOALS.contains(c.goal()))throw inconsistent();
        if("SUPPORTED".equals(c.roleStatus())){
            if(c.recognizedRole()==null||!RoleSkillRubric.VERSION.equals(c.rubricVersion())||RoleSkillRubric.resolve(c.recognizedRole()).filter(r->r.label().equals(c.recognizedRole())).isEmpty())throw inconsistent();
        }else if(c.recognizedRole()!=null||c.rubricVersion()!=null)throw inconsistent();
        if(!Objects.equals(o.comparisonKey(),compareKey(c))||o.roadmapKey()!=null&&!o.roadmapKey().matches("[a-f0-9]{64}"))throw inconsistent();
        try{Instant.parse(o.observedAt());}catch(RuntimeException malformed){throw inconsistent();}
        verifyPair(o.metrics(),"roleMatchedRequirements","roleTotalRequirements");verifyPair(o.metrics(),"roadmapChecked","roadmapTotal");
        verifyPair(o.metrics(),"resumesTextAvailable","resumesSaved");verifyPair(o.metrics(),"projectsMarkedCompleted","projectsRecorded");verifyPair(o.metrics(),"projectsReviewed","projectsRecorded");
        verifyPair(o.metrics(),"interviewSessionsCompleted","interviewSessionsRecorded");verifyPair(o.metrics(),"guidedTasksCompleted","guidedTasksTotal");
        for(String key:List.of("applicationsCurrentlyApplied","applicationsCurrentlyInterview","applicationsCurrentlyOffer","applicationsCurrentlyAccepted","applicationsRecordedApplied","applicationsWithRecordedDate"))verifyPair(o.metrics(),key,"applicationsTracked");
        if((o.roadmapKey()==null)!=(o.metrics().get("roadmapTotal")==null))throw inconsistent();
    }
    private static void verifyPair(Map<String,Integer> values,String part,String total){Integer p=values.get(part),t=values.get(total);if(p!=null&&(t==null||p>t))throw inconsistent();}
    /** Explicit GENERAL current summary for the central AI preview only.
     * No observation timestamp, identifiers, fingerprints, history or raw text. */
    Map<String,Object> aiContext(OwnerScope.Identity owner){
        var o=current(owner,"GENERAL");Map<String,Object> safe=new LinkedHashMap<>();
        var c=o.context();safe.put("scope","CURRENT_GENERAL_PROGRESS_COUNTS");safe.put("definitionVersion",VERSION);
        if(c.recognizedRole()!=null)safe.put("recognizedTargetRole",c.recognizedRole());if(c.goal()!=null)safe.put("recordedGoal",c.goal());
        Map<String,Integer> metrics=new TreeMap<>();
        for(String key:List.of("recordedSkills","roleMatchedRequirements","roleTotalRequirements","roadmapChecked","roadmapTotal","resumesSaved","projectsRecorded","projectsMarkedCompleted","interviewSessionsCompleted","applicationsTracked","applicationsRecordedApplied","guidedTasksTotal","guidedTasksCompleted")){
            Integer v=o.metrics().get(key);if(v!=null)metrics.put(key,v);
        }
        safe.put("recordedCounts",metrics);safe.put("status",metrics.isEmpty()?"NOT_AVAILABLE":"AVAILABLE");return safe;
    }
}

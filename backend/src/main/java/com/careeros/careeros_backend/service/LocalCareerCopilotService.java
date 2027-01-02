package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.SkillGapResponse;
import com.careeros.careeros_backend.repository.ApplicationRepository;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import com.careeros.careeros_backend.repository.ResumeRepository;
import com.careeros.careeros_backend.model.Application;
import com.careeros.careeros_backend.security.OwnerScope;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@Service
@RequiredArgsConstructor
public class LocalCareerCopilotService {
    private final LocalSkillGapService skillGap;
    private final LocalRoadmapService roadmap;
    private final LocalResumeReviewService resume;
    private final LocalPortfolioService portfolio;
    private final ApplicationRepository applications;
    private final StudentProfileRepository profiles;
    private final ResumeRepository resumes;
    public record Request(String question){}
    public record Link(String label,String path){}
    public record Answer(String topic,String response,List<String> evidence,List<Link> links,boolean supported,String version){}
    enum Topic { INTERVIEW_OUTCOMES, SKILLS, COMPANY, PROFILE, PROJECTS, RESUME, ROADMAP, TRACKER, INTERVIEW_PREP, PRIORITIES, UNSUPPORTED }
    static Topic topic(String question){
        String q=question.strip().toLowerCase(Locale.ROOT);
        if(q.matches("(?s).*(?:why.*(?:interview|reject|response|callback)|not getting interviews|no interviews|why.*not.*(?:job|internship)).*"))return Topic.INTERVIEW_OUTCOMES;
        if(q.matches("(?s).*(?:dream company|target company|reach.*company|prepare.*company).*"))return Topic.COMPANY;
        if(q.matches("(?s).*(?:how strong.*profile|profile.*(?:strong|strength|review)|review.*profile).*"))return Topic.PROFILE;
        if(LocalCareerPriorityGuidance.matches(q))return Topic.PRIORITIES;
        if(q.matches("(?s).*(?:skills?|learn next|skill gap).*"))return Topic.SKILLS;
        if(q.matches("(?s).*(?:roadmap|milestones?|learning plan|study plan).*"))return Topic.ROADMAP;
        if(q.matches("(?s).*(?:projects?|portfolio).*"))return Topic.PROJECTS;
        if(q.matches("(?s).*(?:resume|résumé|\\bcv\\b|\\bats\\b).*"))return Topic.RESUME;
        if(q.matches("(?s).*(?:application tracker|applications?|apply|internships?|jobs?).*"))return Topic.TRACKER;
        if(q.matches("(?s).*(?:interview|practice questions?).*"))return Topic.INTERVIEW_PREP;
        return Topic.UNSUPPORTED;
    }
    public Answer ask(String email,Request request){
        String q=request==null?null:request.question();
        if(q==null||q.codePoints().allMatch(c->Character.isWhitespace(c)||Character.isSpaceChar(c))||q.length()>500||q.codePoints().anyMatch(c->Character.isISOControl(c)&&c!='\n'&&c!='\r'&&c!='\t'))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter a question of 1–500 characters.");
        Topic topic=topic(q);
        return switch(topic){
            case INTERVIEW_OUTCOMES -> outcomes(email);
            case SKILLS -> skills(email);
            case COMPANY -> company(email);
            case PROFILE -> profile(email);
            case PROJECTS -> projects(email);
            case RESUME -> resume(email);
            case ROADMAP -> roadmap(email);
            case TRACKER -> tracker(email);
            case INTERVIEW_PREP -> prep(email);
            case PRIORITIES -> priorities(email,q);
            default -> answer(topic,"I support local guidance about your academic priorities, current profile, role skills, roadmap, resume checklist, projects and tracked applications. I cannot answer general factual questions, retrieve recruiter feedback or research companies. Try a suggested question or open a relevant page.",List.of(),false,link("Skill Gap","/skill-gap"),link("Resume Center","/resume-center"),link("Career Roadmap","/roadmap"));
        };
    }
    private Answer priorities(String email,String question){
        var profile=OwnedStudentRecords.profile(profiles,email).orElse(null);
        var projects=profile==null?null:portfolio.list(email);
        Boolean hasResume=LocalCareerPriorityGuidance.needsResume(profile,question)?OwnedStudentRecords.hasResume(resumes,email):null;
        var advice=LocalCareerPriorityGuidance.advise(profile,question,projects,hasResume);
        var links=new ArrayList<Link>();
        if(advice.needsProfile())links.add(link("Edit Profile","/profile/edit"));
        if(advice.exploring())links.add(link("Career Explorer","/career-explorer"));
        else links.add(link("Skill Gap","/skill-gap"));
        links.add(link("Project Intelligence","/project-intelligence"));
        if(advice.internship())links.add(link("Internships","/internships"));
        if(advice.placement())links.add(link("Interview Prep","/interview-prep"));
        links.add(link("Career Roadmap","/roadmap"));
        return answer(Topic.PRIORITIES,advice.text(),advice.evidence(),true,links.stream().limit(4).toArray(Link[]::new));
    }
    private Answer outcomes(String email){
        var own=ownedApplications(email);
        long total=own.size(), interviews=own.stream().filter(x->"INTERVIEW".equals(x.getStatus())).count(), applied=own.stream().filter(x->"APPLIED".equals(x.getStatus())).count();
        var r=resume.review(email);
        String text="I cannot know why employers did or did not invite you. Your tracker currently contains "+total+" entries: "+applied+" marked APPLIED and "+interviews+" marked INTERVIEW. These are current self-reported statuses, not a response rate or a complete history.\n\n";
        text+="READY".equals(r.status())?"Your resume has "+found(r)+" of "+r.checklist().size()+" document checklist signals. "+r.nextMilestone()+"\n\n":r.message()+"\n\n";
        text+="Next: verify requirements on original postings, tailor truthful project evidence to each role, track the date and outcome yourself, and ask for employer feedback if appropriate. A missing interview does not establish a particular weakness.";
        return answer(Topic.INTERVIEW_OUTCOMES,text,List.of("Private application tracker","Current resume document checklist"),true,link("Application Tracker","/application-tracker"),link("Resume Center","/resume-center"),link("Internship Opportunities","/internships"));
    }
    private Answer skills(String email){
        var s=skillGap.get(email);if(!ready(s))return missing(Topic.SKILLS,s);
        String text="Target role: "+s.getTargetRole()+". Your declared skills cover "+s.getSkillMatchPercentage()+"% of the weighted local learning rubric, not verified ability or hiring chance.\n\n";
        text+=s.getPrioritySkills().isEmpty()?"No stated gaps in this rubric. Demonstrate the skills in practice and compare with actual internship requirements.":"Start with "+String.join(", ",s.getPrioritySkills())+". Work in foundation-first order: learn the concept, implement a small example yourself, test it, and explain a mistake you fixed.";
        return answer(Topic.SKILLS,text,List.of("Current profile and Skill Gap rubric"),true,link("Skill Gap","/skill-gap"),link("Career Roadmap","/roadmap"),link("Learning Resources","/resources"));
    }
    private Answer company(String email){
        var s=skillGap.get(email);
        String text="I cannot know a company's current hiring criteria or predict selection. Choose a specific public opening and check its official eligibility, responsibilities, deadlines and technologies.\n\n";
        text+=ready(s)?"For "+s.getTargetRole()+", "+(s.getPrioritySkills().isEmpty()?"demonstrate your declared role skills on a project.":"practice "+String.join(", ",s.getPrioritySkills())+" first.")+"\n\n":s.getScoreExplanation()+"\n\n";
        text+="Build one relevant project, tailor accurate resume bullets to documented requirements, prepare to explain your own trade-offs, and track applications. Use the opportunity search or directly visit the employer's official careers page yourself; I did not search any companies.";
        return answer(Topic.COMPANY,text,List.of("Current profile and Skill Gap rubric"),true,link("Skill Gap","/skill-gap"),link("Job Opportunities","/jobs"),link("Internships","/internships"),link("Application Tracker","/application-tracker"));
    }
    private Answer profile(String email){
        var s=skillGap.get(email);var r=resume.review(email);var p=portfolio.list(email);
        long completed=p.stream().filter(x->"COMPLETED".equals(x.status())).count();
        String text="There is no overall employability score. Your current evidence:\n";
        text+=ready(s)?"• "+s.getSkillMatchPercentage()+"% declared role-rubric coverage for "+s.getTargetRole()+".\n":"• "+s.getScoreExplanation()+"\n";
        text+="• "+("READY".equals(r.status())?found(r)+" of "+r.checklist().size()+" resume text signals detected.":r.message())+"\n• "+p.size()+" private portfolio entries, "+completed+" marked completed by you.\n\n";
        text+="These signals measure recorded information, not proficiency or recruiter judgment. "+(ready(s)&&!s.getPrioritySkills().isEmpty()?"Practice "+s.getPrioritySkills().get(0)+" and document a real result.":"Review missing information, improve truthful project evidence, and check your plan.");
        return answer(Topic.PROFILE,text,List.of("Current profile and Skill Gap","Resume checklist","Private portfolio"),true,link("Skill Gap","/skill-gap"),link("Resume Center","/resume-center"),link("Project Intelligence","/project-intelligence"));
    }
    private Answer projects(String email){
        var s=skillGap.get(email);if(!ready(s))return missing(Topic.PROJECTS,s);
        var p=portfolio.list(email);long active=p.stream().filter(x->"IN_PROGRESS".equals(x.status())).count();
        String text="For "+s.getTargetRole()+", your reviewed local role rubric suggests:\n"+numbered(s.getRecommendedProjects())+"\n\nYou have "+p.size()+" recorded projects, "+active+" marked in progress. ";
        text+=active>0?"Consider finishing and documenting one existing project before starting another. ":"Choose one project and keep its scope small. ";
        text+="Define requirements, implement the core workflow yourself, test success/failure cases and describe your own contribution. Add it to your private portfolio; optional public repository evidence review checks filenames only.";
        return answer(Topic.PROJECTS,text,List.of("Current role rubric project suggestions","Private portfolio"),true,link("Project Intelligence","/project-intelligence"),link("Career Roadmap","/roadmap"));
    }
    private Answer resume(String email){
        var r=resume.review(email);
        String text="READY".equals(r.status())?"Your current PDF has "+found(r)+" of "+r.checklist().size()+" document checklist signals. This is not an ATS score or a recruiter assessment.\n\n"+(r.gaps().isEmpty()?"No specific foundational edit was suggested from the available text; review substantive evidence, optional sections and accuracy.":"Review these checklist items:\n"+numbered(r.gaps()))+"\n\nNext: "+r.nextMilestone():r.message();
        return answer(Topic.RESUME,text,List.of("Current private PDF text checklist"),true,link("Resume Center","/resume-center"),link("Skill Gap","/skill-gap"));
    }
    private Answer roadmap(String email){
        var p=roadmap.get(email);
        String text="READY".equals(p.status())?"Your current "+p.targetRole()+" plan has "+p.completedCount()+" of "+p.milestones().size()+" milestones checked by you.\n\nNext: "+p.nextAction()+".\n\nCompletion is self-reported, not a timeline to placement. Work on one milestone and test/document what you learned.":p.message();
        return answer(Topic.ROADMAP,text,List.of("Current role roadmap and private milestone checks"),true,link("Career Roadmap","/roadmap"),link("Learning Resources","/resources"));
    }
    private Answer tracker(String email){
        var own=ownedApplications(email);
        long total=own.size(),saved=own.stream().filter(x->"SAVED".equals(x.getStatus())).count(),applied=own.stream().filter(x->"APPLIED".equals(x.getStatus())).count();
        return answer(Topic.TRACKER,"You have "+total+" private tracker entries: "+saved+" marked SAVED and "+applied+" marked APPLIED. These are current statuses, not applications submitted by CareerOS.\n\nReview original vacancy requirements, deadlines and eligibility; apply yourself if suitable, then update the date/status and track outcomes. I did not search for live vacancies or contact employers.",List.of("Private application tracker"),true,link("Internship Opportunities","/internships"),link("Job Opportunities","/jobs"),link("Application Tracker","/application-tracker"));
    }
    private Answer prep(String email){
        var s=skillGap.get(email);
        String text=(ready(s)?"For "+s.getTargetRole()+", "+(s.getPrioritySkills().isEmpty()?"choose one declared core skill to explain.":"practice explaining "+s.getPrioritySkills().get(0)+"."):s.getScoreExplanation())+"\n\nChoose one project. Explain the problem, your implementation, one failure, how you tested it, and a trade-off. Reproduce a small coding task without generated answers. Ask an interviewer for clarification when needed. I cannot predict the employer's interview questions.";
        return answer(Topic.INTERVIEW_PREP,text,List.of("Current role rubric"),true,link("Skill Gap","/skill-gap"),link("Project Intelligence","/project-intelligence"),link("Learning Resources","/resources"));
    }
    private List<Application> ownedApplications(String email){
        var owner=OwnerScope.require(email);
        List<String> ids=owner.legacyUnboundAllowed()?Arrays.asList(owner.accountId(),null):List.of(owner.accountId());
        return applications.findAllOwned(owner.email(),ids).stream()
            .filter(a->owner.email().equals(a.getEmail())&&owner.canAccess(a.getOwnerAccountId())).toList();
    }
    private static long found(LocalResumeReviewService.Review r){return r.checklist().stream().filter(LocalResumeReviewService.Check::found).count();}
    private static boolean ready(SkillGapResponse s){return "READY".equals(s.getAnalysisStatus());}
    private static Answer missing(Topic topic,SkillGapResponse s){return answer(topic,s.getScoreExplanation()+"\n\nUpdate the profile to generate a reviewed local plan. No role-specific score or suggestion has been invented.",List.of("Current profile and Skill Gap status"),true,link("Edit Profile","/profile/edit"),link("Skill Gap","/skill-gap"));}
    private static String numbered(List<String> lines){StringBuilder b=new StringBuilder();for(int i=0;i<Math.min(lines.size(),5);i++)b.append(i+1).append(". ").append(lines.get(i)).append("\n");return b.toString().strip();}
    private static Link link(String label,String path){return new Link(label,path);}
    private static Answer answer(Topic topic,String response,List<String> evidence,boolean supported,Link... links){return new Answer(topic.name(),response,List.copyOf(evidence),List.of(links),supported,"local-copilot-v1");}
}

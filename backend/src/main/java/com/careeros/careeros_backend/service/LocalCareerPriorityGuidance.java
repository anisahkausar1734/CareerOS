package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import java.time.Year;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Local, bounded career-stage advice. Question text selects an intent, never writes profile data. */
final class LocalCareerPriorityGuidance {
    private LocalCareerPriorityGuidance() {}

    private static final String YEAR = "(?:first|1st|1|second|2nd|2|third|3rd|3|fourth|4th|4|final)[ -]+year|year[ -]+[1-4]";
    private static final Pattern YEAR_MENTION = Pattern.compile("\\b("+YEAR+")\\b");
    private static final String ACTION = "(?:prioriti[sz]e|priorti[sz]e|focus on|concentrate on|work on|learn first)";
    private static final Pattern QUESTION = Pattern.compile("\\b(?:what (?:should|can|do|must) i "+ACTION+"|what (?:should i|do i need to) do next|what to "+ACTION+"|what (?:are|should be) my priorities|what (?:is|should be) my priority|which areas should i focus on|what should my (?:focus|priority) be)\\b");
    // A direct priority question may stand alone; any introductory clause or trailing
    // qualifier must refer to the student's stage or career, not a generic factual topic.
    private static final Pattern INTRO = Pattern.compile("(?:i am|i'm|im|as) (?:currently )?(?:a |in |in my |in the |a student in |a college student in |a university student in )?(?:"+YEAR+")(?: (?:of (?:my |the )?(?:college|university|degree|btech|b\\.tech)|(?:college |university |engineering |cse |btech |b\\.tech )?student))?(?: and(?: i want to know)?)?");
    private static final Pattern QUALIFIERS = Pattern.compile("(?:(?:right now|now|next|this semester|this year|at this stage|at this point|in college|in university)|(?:(?:in|during|for) (?:my |the )?(?:"+YEAR+")(?: of (?:my |the )?(?:college|university|degree|btech|b\\.tech))?)|(?:as (?:a |an )?(?:"+YEAR+") (?:college |university |engineering |cse )?student)|(?:for|in|to prepare for) (?:my |a )?(?:career|career development|college|university|placements?|internships?|internship search|job search|higher studies|future))(?: (?:right now|now|next))?");

    static boolean matches(String question) {
        String q=normalize(question);
        Matcher m=QUESTION.matcher(q);
        if(!m.find()) return false;
        String before=q.substring(0,m.start()).replaceAll("[\\s,.!?;:–—-]+$", "").strip();
        String after=q.substring(m.end()).replaceAll("^[\\s,.!?;:–—-]+|[\\s,.!?;:–—-]+$", "").strip();
        return (before.isEmpty()||INTRO.matcher(before).matches())&&(after.isEmpty()||QUALIFIERS.matcher(after).matches());
    }

    private static String normalize(String value) {
        return value==null?"":value.strip().toLowerCase(Locale.ROOT).replace('’','\'').replaceAll("\\s+"," ");
    }
    static int stage(String raw) {
        return switch(normalize(raw).replace('-', ' ')) {
            case "1","1st","1st year","first","first year","year 1","1 year" -> 1;
            case "2","2nd","2nd year","second","second year","year 2","2 year" -> 2;
            case "3","3rd","3rd year","third","third year","year 3","3 year" -> 3;
            case "4","4th","4th year","fourth","fourth year","final","final year","year 4","4 year" -> 4;
            default -> 0;
        };
    }
    static int mentionedStage(String question) {
        Matcher m=YEAR_MENTION.matcher(normalize(question));int found=0;
        while(m.find()) { int current=stage(m.group(1)); if(found!=0&&found!=current)return 0; found=current; }
        return found;
    }
    static int effectiveStage(StudentProfile profile,String question) {
        int asked=mentionedStage(question);
        return asked!=0?asked:stage(profile==null?null:profile.getCurrentYear());
    }
    private static String stageLabel(int stage) {return switch(stage){case 1->"first year";case 2->"second year";case 3->"third year";case 4->"final year";default->"academic year";};}
    private static String goal(StudentProfile profile) {return profile==null?"":StudentProfileService.readNextGoals(profile).stream().findFirst().orElse("");}
    static boolean needsResume(StudentProfile profile,String question) {
        return profile!=null&&(goal(profile).isBlank()&&effectiveStage(profile,question)>=3||Set.of("FIND_INTERNSHIP","PREPARE_PLACEMENTS").contains(goal(profile)));
    }

    record Advice(String text,List<String> evidence,boolean needsProfile,boolean exploring,boolean higherStudies,boolean internship,boolean placement){}
    static Advice advise(StudentProfile profile,String question,List<LocalPortfolioService.Entry> projects,Boolean resumePresent) {
        int saved=stage(profile==null?null:profile.getCurrentYear()),asked=mentionedStage(question),stage=effectiveStage(profile,question);
        String goal=goal(profile);
        Optional<RoleSkillRubric.Role> role=profile==null||Boolean.TRUE.equals(profile.getExploring())?Optional.empty():RoleSkillRubric.resolve(profile.getDreamRole());
        boolean exploring=profile==null||Boolean.TRUE.equals(profile.getExploring())||profile.getDreamRole()==null||profile.getDreamRole().isBlank();
        var skills=profile==null?Map.<String,String>of():RoleSkillRubric.normalizeDeclared(profile.getSkills());
        var coverage=role.map(r->RoleSkillRubric.evaluate(r,skills.values()));
        List<String> evidence=new ArrayList<>();
        if(profile!=null)evidence.add("Saved profile (self-reported)");
        if(coverage.isPresent()&&!skills.isEmpty())evidence.add("Current role skill rubric");
        if(projects!=null)evidence.add("Recorded portfolio status");
        if(resumePresent!=null)evidence.add("Private resume presence (not quality)");

        StringBuilder heading=new StringBuilder();
        if(asked!=0&&saved!=0&&asked!=saved)heading.append("You mentioned ").append(stageLabel(asked)).append(", but your profile says ").append(stageLabel(saved)).append(". Check your profile; this guidance uses the year in your question.\n");
        else if(saved==0)heading.append(stage==0?"Your academic year is not saved; update your profile for a more specific plan.\n":"Your academic year is not saved; using the year you mentioned.\n");
        heading.append(stage==0?"Start with these priorities":"Priorities for "+stageLabel(stage));
        if(role.isPresent()) heading.append(" · ").append(role.get().label());
        Integer graduation=profile==null?null:profile.getGraduationYear();
        int current=Year.now().getValue();
        if(graduation!=null&&graduation>=current&&graduation<=current+10)heading.append(" · graduation recorded: ").append(graduation);
        heading.append(".");

        String skillStep;
        if(exploring) skillStep=stage>=3?"Compare two career paths using real role requirements; pick one to practise this week.":"Explore two career paths with small practical tasks before choosing a direction.";
        else if(coverage.isEmpty())skillStep="Check requirements for your saved target role; the local skill rubric does not cover it yet.";
        else if(skills.isEmpty()) skillStep="List the skills you have actually practised; try one small "+role.get().foundation().get(0).label()+" exercise.";
        else {var gaps=coverage.get().foundationGaps();if(gaps.isEmpty())gaps=coverage.get().laterGaps();
            skillStep=gaps.isEmpty()?"Demonstrate one listed core skill independently; test it and explain a mistake you fixed.":"Practise "+gaps.get(0)+", an uncovered requirement in your declared-skill rubric, with one small tested exercise.";
        }
        if(stage==1&&!exploring)skillStep="Build your foundation. "+skillStep;
        String projectStep;
        if(projects==null)projectStep="Build one small project and document what you implemented.";
        else if(projects.stream().anyMatch(p->"IN_PROGRESS".equals(p.status())))projectStep="Finish one project marked in progress; test it and document your own contribution.";
        else if(projects.stream().anyMatch(p->"COMPLETED".equals(p.status())))projectStep="Strengthen one project marked completed with tests, run instructions and an honest contribution summary.";
        else if(projects.stream().anyMatch(p->"PLANNED".equals(p.status())))projectStep="Choose one planned project; complete a small working feature, test it and document it.";
        else projectStep="Build one small working project, test its core workflow and add it to your portfolio.";
        String resumeStep=Boolean.TRUE.equals(resumePresent)?"Review your resume against actual requirements and link truthful project evidence.":Boolean.FALSE.equals(resumePresent)?"Create a concise resume with truthful project evidence.":"Prepare a concise resume with truthful project evidence.";
        boolean higher="HIGHER_STUDIES".equals(goal);
        boolean internship="FIND_INTERNSHIP".equals(goal)||stage==3&&goal.isBlank();
        boolean placement="PREPARE_PLACEMENTS".equals(goal)||stage==4&&goal.isBlank();
        String goalStep=switch(goal){
            case "HIGHER_STUDIES" -> "Compare two programs or research areas using official prerequisites, deadlines and costs; prepare one relevant project.";
            case "FIND_INTERNSHIP" -> resumeStep+" Verify eligibility and timing before applying.";
            case "PREPARE_PLACEMENTS" -> resumeStep+" Practise explaining a project and one coding task.";
            case "LEARN_SKILLS" -> "Use Learning Resources and your roadmap to schedule one practice task; test your result before adding a skill.";
            case "BUILD_PROJECTS" -> "Record one measurable project milestone and verify it works before adding features.";
            case "EXPLORE_CAREERS","NOT_SURE" -> "Compare actual responsibilities from two roles and note which tasks you enjoyed.";
            default -> stage==4?resumeStep+" Practise one interview question independently.":stage==3?resumeStep+" Check internship requirements and deadlines.":stage==2?"Compare a few internship requirements to identify which skills to practise next.":"Keep a weekly learning routine; explain what you learned in your own words.";
        };
        List<String> steps=new ArrayList<>();
        if(exploring){steps.add(skillStep);steps.add(projectStep);if(!Set.of("EXPLORE_CAREERS","NOT_SURE").contains(goal))steps.add(goalStep);}
        else if(stage>=3&&(higher||internship||placement)) {steps.add(goalStep);steps.add(projectStep);steps.add(skillStep);}
        else if("BUILD_PROJECTS".equals(goal)){steps.add(projectStep);steps.add(skillStep);steps.add(goalStep);}
        else {steps.add(skillStep);steps.add(projectStep);steps.add(goalStep);}
        Integer hours=profile==null?null:profile.getWeeklyHours();
        if(hours!=null&&hours>=0&&hours<=40)heading.append(hours==0?" Your saved weekly availability is 0 hours; set a realistic time before scheduling.":" With "+hours+" h/week, "+(hours<=3?"do one small task at a time.":"spend about half on the first priority, then divide the rest."));
        else heading.append(" Set a realistic weekly time budget.");
        return new Advice(heading+"\n\n"+numbered(steps),List.copyOf(evidence),saved==0||asked!=0&&saved!=asked,exploring,higher,internship,placement);
    }
    private static String numbered(List<String> steps){StringBuilder text=new StringBuilder();for(int i=0;i<steps.size();i++)text.append(i+1).append(". ").append(steps.get(i)).append("\n");return text.toString().strip();}
}

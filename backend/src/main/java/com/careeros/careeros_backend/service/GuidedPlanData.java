package com.careeros.careeros_backend.service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.*;
import tools.jackson.databind.json.JsonMapper;

/** Bounded local plan snapshot, not a server-generated factual assessment.
 * No arbitrary URLs, raw question, provider result or profile document accepted. */
public final class GuidedPlanData {
    private GuidedPlanData(){}
    static final int MAX_TASKS=12,MAX_BYTES=64*1024;
    static final Set<String> PATHS=Set.of("/profile/edit","/profile-setup","/skill-gap","/roadmap","/roadmap?view=explore","/career-explorer","/resources","/projects","/project-intelligence","/resume-center","/resume-center?view=builder","/resume-center?tab=ats","/resume-refinement","/application-tracker","/interview-prep","/jobs","/jobs?mode=analyze","/internships","/internships?mode=analyze","/copilot?tab=guidance");
    static final Set<String> PRIORITIES=Set.of("START_NOW","NEXT","LATER"),STATUSES=Set.of("TODO","IN_PROGRESS","COMPLETED","POSTPONED");
    private static final JsonMapper JSON=JsonMapper.builder().enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY).enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build();
    public record Task(String id,String title,String reason,String priority,Integer minutes,String outcome,String path,String status,String dueDate){
        @Override public String toString(){return "Guided task[redacted]";}
    }
    public record Plan(String priority,String title,String summary,String reason,List<String> strengths,List<String> improvements,List<Task> tasks){
        @Override public String toString(){return "Guided plan[redacted]";}
    }
    public record CreateRequest(String operationId,Plan plan){@Override public String toString(){return "Guided plan create[redacted]";}}
    public record EditRequest(Long expectedRevision,Boolean refreshContext,Plan plan){@Override public String toString(){return "Guided plan edit[redacted]";}}
    static ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Check the plan text, task count, dates and supported CareerOS actions.");}
    static ResponseStatusException unavailable(){return new ResponseStatusException(HttpStatus.CONFLICT,"Saved plan storage could not be validated. Refresh before editing.");}
    private static String text(String value,int max,boolean required,boolean multiline){
        if(value==null||value.length()>max||value.codePoints().anyMatch(c->Character.getType(c)==Character.FORMAT||c>=0xd800&&c<=0xdfff||Character.isISOControl(c)&&(!multiline||c!='\n'&&c!='\r'&&c!='\t')))throw invalid();
        String out=value.replace("\r\n","\n").replace('\r','\n').strip();
        if(required&&out.isEmpty())throw invalid();return out;
    }
    private static List<String> entries(List<String> entries){
        if(entries==null||entries.size()>8)throw invalid();
        return entries.stream().map(s->text(s,300,true,true)).toList();
    }
    static Plan normalized(Plan plan){
        if(plan==null||plan.priority()==null||!plan.priority().matches("[a-z0-9][a-z0-9_-]{0,47}")||plan.tasks()==null||plan.tasks().size()>MAX_TASKS)throw invalid();
        List<Task> tasks=new ArrayList<>();Set<String> ids=new HashSet<>();
        for(Task t:plan.tasks()){
            if(t==null||t.id()==null||!t.id().matches("[A-Za-z0-9][A-Za-z0-9_-]{0,63}")||!ids.add(t.id())||t.priority()==null||!PRIORITIES.contains(t.priority())||t.status()==null||!STATUSES.contains(t.status())||t.minutes()!=null&&(t.minutes()<0||t.minutes()>240)||t.path()!=null&&!PATHS.contains(t.path()))throw invalid();
            String date=t.dueDate();
            if(date!=null){
                try{if(!date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))throw invalid();LocalDate d=LocalDate.parse(date);if(d.getYear()<1900||d.getYear()>2100)throw invalid();}
                catch(DateTimeParseException bad){throw invalid();}
            }
            tasks.add(new Task(t.id(),text(t.title(),150,true,false),text(t.reason(),500,false,true),t.priority(),t.minutes(),text(t.outcome(),400,false,true),t.path(),t.status(),date));
        }
        return new Plan(plan.priority(),text(plan.title(),100,true,false),text(plan.summary(),1000,false,true),text(plan.reason(),800,false,true),entries(plan.strengths()),entries(plan.improvements()),List.copyOf(tasks));
    }
    static String encode(Plan raw){
        String json=JSON.writeValueAsString(normalized(raw));
        if(json.getBytes(StandardCharsets.UTF_8).length>MAX_BYTES)throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,"Saved plan exceeds the private storage limit.");
        return json;
    }
    static Plan decode(String raw){
        try{
            if(raw==null||raw.getBytes(StandardCharsets.UTF_8).length>MAX_BYTES)throw invalid();
            validatePlan(JSON.readTree(raw));Plan plan=normalized(JSON.readValue(raw,Plan.class));
            if(!raw.equals(encode(plan)))throw invalid();return plan;
        }catch(RuntimeException malformed){throw unavailable();}
    }
    public static void validateRequest(JsonNode root,boolean create){
        exact(root,create?Set.of("operationId","plan"):Set.of("expectedRevision","refreshContext","plan"));
        if(create){if(!root.get("operationId").isTextual())throw invalid();}
        else if(!root.get("expectedRevision").isIntegralNumber()||!root.get("expectedRevision").canConvertToLong()||!root.get("refreshContext").isBoolean())throw invalid();
        validatePlan(root.get("plan"));
    }
    private static void exact(JsonNode node,Set<String> required){if(node==null||!node.isObject()||!new HashSet<>(node.propertyNames()).equals(required))throw invalid();}
    private static void strings(JsonNode root,String... names){for(String field:names)if(!root.get(field).isTextual())throw invalid();}
    private static void validatePlan(JsonNode node){
        exact(node,Set.of("priority","title","summary","reason","strengths","improvements","tasks"));strings(node,"priority","title","summary","reason");
        for(String field:List.of("strengths","improvements")){JsonNode list=node.get(field);if(!list.isArray()||list.size()>8)throw invalid();for(JsonNode entry:list)if(!entry.isTextual())throw invalid();}
        JsonNode tasks=node.get("tasks");if(!tasks.isArray()||tasks.size()>MAX_TASKS)throw invalid();
        for(JsonNode task:tasks){
            exact(task,Set.of("id","title","reason","priority","minutes","outcome","path","status","dueDate"));strings(task,"id","title","reason","priority","outcome","status");
            JsonNode minutes=task.get("minutes");if(!minutes.isNull()&&(!minutes.isIntegralNumber()||!minutes.canConvertToInt()))throw invalid();
            for(String field:List.of("path","dueDate"))if(!task.get(field).isNull()&&!task.get(field).isTextual())throw invalid();
        }
    }
}

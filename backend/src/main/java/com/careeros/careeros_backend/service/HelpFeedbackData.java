package com.careeros.careeros_backend.service;

import java.time.Instant;
import java.util.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Private student-authored notes, not a delivered support ticket or an operator queue. */
public final class HelpFeedbackData {
    private HelpFeedbackData(){}
    static final int MAX_ENTRIES=30,MAX_FOLLOWUPS=5;
    static final Set<String> CATEGORIES=Set.of("BUG","SUGGESTION","GENERAL_FEEDBACK","HELP","AI_FEEDBACK");
    static final Set<String> FEATURES=Set.of("GENERAL","HOME","CAREER_EXPLORER","CAREER_COPILOT","SKILL_GAP","ROADMAP","LEARNING_RESOURCES","PROJECT_INTELLIGENCE","RESUME_CENTER","RESUME_REFINEMENT","OPPORTUNITIES","APPLICATION_TRACKER","INTERVIEW_PREP","CAREER_PROGRESS","PROFESSIONAL_RECORDS","NOTIFICATIONS","ACCOUNT_PRIVACY","OTHER");
    static final Set<String> FREQUENCIES=Set.of("UNKNOWN","ONCE","SOMETIMES","ALWAYS");
    private static final JsonMapper MAPPER=JsonMapper.builder().build();
    public record CreateRequest(Long expectedRevision,String operationId,String category,String feature,String title,String description,String steps,String expectedBehavior,String actualBehavior,String frequency,Integer rating,String feedbackReason,Boolean technicalMetadata) {
        @Override public String toString(){return "Private help request[redacted]";}
    }
    public record EditRequest(Long expectedRevision,Boolean closed,String followUp) {
        @Override public String toString(){return "Private help update[redacted]";}
    }
    public record Metadata(String feature,String version){}
    public record FollowUp(String text,String at) {
        @Override public String toString(){return "Private follow-up[redacted]";}
    }
    public record Entry(String id,String category,String feature,String title,String description,String steps,String expectedBehavior,String actualBehavior,String frequency,Integer rating,String feedbackReason,Metadata technicalMetadata,String status,String createdAt,String updatedAt,List<FollowUp> followUps) {
        @Override public String toString(){return "Private help entry[redacted]";}
    }
    public record View(long revision,List<Entry> entries) {
        @Override public String toString(){return "Private help view[redacted]";}
    }
    static ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Check required help log fields and allowed limits.");}
    static ResponseStatusException unavailable(){return new ResponseStatusException(HttpStatus.CONFLICT,"Saved help log could not be validated. Refresh before editing.");}
    static String id(String raw){if(raw==null||!raw.matches("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}"))throw invalid();return raw;}
    static String choice(String raw,Set<String> values){if(raw==null||!values.contains(raw))throw invalid();return raw;}
    static String plain(String raw,int max,boolean multiline,boolean required){
        if(raw==null)raw="";
        if(raw.length()>max||raw.codePoints().anyMatch(c->Character.getType(c)==Character.FORMAT||c>=0xd800&&c<=0xdfff||Character.isISOControl(c)&&!(multiline&&(c=='\n'||c=='\r'||c=='\t'))))throw invalid();
        raw=raw.replace("\r\n","\n").replace('\r','\n').strip();
        if(required&&raw.isEmpty())throw invalid();return raw;
    }
    static Entry newEntry(CreateRequest r,String at){
        if(r==null)throw invalid();
        String category=choice(r.category(),CATEGORIES),feature=choice(r.feature(),FEATURES);
        String frequency=r.frequency()==null||r.frequency().isBlank()?null:choice(r.frequency(),FREQUENCIES);
        if(r.rating()!=null&&(r.rating()<1||r.rating()>5))throw invalid();
        return new Entry(id(r.operationId()),category,feature,plain(r.title(),150,false,true),plain(r.description(),1500,true,true),plain(r.steps(),500,true,false),plain(r.expectedBehavior(),500,true,false),plain(r.actualBehavior(),500,true,false),frequency,r.rating(),plain(r.feedbackReason(),300,true,false),Boolean.TRUE.equals(r.technicalMetadata())?new Metadata(feature,"help-log-v1"):null,"OPEN",at,at,List.of());
    }
    static boolean sameInput(Entry old,Entry candidate){
        return new Entry(old.id(),old.category(),old.feature(),old.title(),old.description(),old.steps(),old.expectedBehavior(),old.actualBehavior(),old.frequency(),old.rating(),old.feedbackReason(),old.technicalMetadata(),"OPEN",candidate.createdAt(),candidate.updatedAt(),List.of()).equals(candidate);
    }
    static List<Entry> checked(List<Entry> values){
        try {
            if(values==null||values.size()>MAX_ENTRIES)throw invalid();
            Set<String> ids=new HashSet<>();
            for(var e:values){
                if(e==null||!ids.add(id(e.id()))||!Set.of("OPEN","CLOSED").contains(e.status()))throw invalid();
                Instant created=Instant.parse(e.createdAt()),updated=Instant.parse(e.updatedAt());
                if(updated.isBefore(created)||!created.toString().equals(e.createdAt())||!updated.toString().equals(e.updatedAt()))throw invalid();
                var base=newEntry(new CreateRequest(0L,e.id(),e.category(),e.feature(),e.title(),e.description(),e.steps(),e.expectedBehavior(),e.actualBehavior(),e.frequency(),e.rating(),e.feedbackReason(),e.technicalMetadata()!=null),e.createdAt());
                if(!sameInput(e,base)||e.followUps()==null||e.followUps().size()>MAX_FOLLOWUPS)throw invalid();
                Instant previous=created;
                for(var f:e.followUps()){Instant event=Instant.parse(f.at());if(!event.toString().equals(f.at())||event.isBefore(previous)||event.isAfter(updated)||!plain(f.text(),500,true,true).equals(f.text()))throw invalid();previous=event;}
            }
            return List.copyOf(values);
        }catch(RuntimeException e){throw unavailable();}
    }
    public static String encode(List<Entry> entries){return MAPPER.writeValueAsString(checked(entries));}
    public static List<Entry> decode(Object raw){
        try{
            if(!(raw instanceof String json)||json.length()>400_000)throw invalid();
            var node=MAPPER.readTree(json);
            if(!node.isArray()||node.size()>MAX_ENTRIES)throw invalid();
            List<Entry> values=new ArrayList<>();
            for(JsonNode n:node)values.add(MAPPER.treeToValue(n,Entry.class));
            return checked(values);
        }catch(RuntimeException e){throw unavailable();}
    }
    public static void validateRequest(JsonNode root,boolean create){
        Set<String> required=create?Set.of("expectedRevision","operationId","category","feature","title","description"):Set.of("expectedRevision");
        Set<String> allowed=create?Set.of("expectedRevision","operationId","category","feature","title","description","steps","expectedBehavior","actualBehavior","frequency","rating","feedbackReason","technicalMetadata"):Set.of("expectedRevision","closed","followUp");
        if(root==null||!root.isObject()||!allowed.containsAll(root.propertyNames())||!root.propertyNames().containsAll(required))throw invalid();
        for(String field:root.propertyNames()){
            JsonNode n=root.get(field);
            if(n.isNull()&&!required.contains(field))continue;
            if(field.equals("expectedRevision")){if(!n.isIntegralNumber()||!n.canConvertToLong())throw invalid();}
            else if(field.equals("rating")){if(!n.isIntegralNumber()||!n.canConvertToInt())throw invalid();}
            else if(field.equals("technicalMetadata")||field.equals("closed")){if(!n.isBoolean())throw invalid();}
            else if(!n.isTextual())throw invalid();
        }
    }
}

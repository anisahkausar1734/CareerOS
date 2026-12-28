package com.careeros.careeros_backend.service;

import java.time.*;
import java.util.*;
import tools.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
public final class NotificationData {
    private NotificationData(){}
    static final int MAX_VISIBLE=100,MAX_MARKERS=500;
    static final Set<String> ACTIONS=Set.of("READ","UNREAD","ARCHIVE","RESTORE","DELETE","READ_ALL","SET_PREFERENCES");
    static final Set<String> CATEGORIES=Set.of("APPLICATIONS","GUIDED_PLANS","CREDENTIALS","INTERVIEW","PROGRESS");
    public record Preferences(Boolean applications,Boolean guidedPlans,Boolean credentials,Boolean interview,Boolean progress,Integer leadDays,String timeZone){}
    public record Marker(String eventKey,Boolean read,Boolean archived,Boolean deleted,String expiresOn){}
    public record Entry(String id,String category,String kind,String title,String message,String priority,String dueDate,String occurredAt,String path,String recordId,boolean read,boolean archived){
        @Override public String toString(){return "Notification[redacted]";}
    }
    public record View(long revision,String observedAt,String today,String timeZone,Preferences preferences,List<Entry> entries,int unreadCount,List<String> unavailableCategories,boolean truncated){
        @Override public String toString(){return "Notification view[redacted]";}
    }
    public record Mutation(Long expectedRevision,String action,List<String> ids,Preferences preferences){}
    static Preferences defaults(){return new Preferences(true,true,true,true,true,3,"Asia/Kolkata");}
    static ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Check notification action, preferences and selected records.");}
    static ResponseStatusException unavailable(){return new ResponseStatusException(HttpStatus.CONFLICT,"Notification state could not be validated. Refresh before editing.");}
    static boolean key(String id){return id!=null&&id.matches("[a-f0-9]{64}");}
    static Preferences preferences(Preferences p){
        if(p==null||p.applications()==null||p.guidedPlans()==null||p.credentials()==null||p.interview()==null||p.progress()==null||p.leadDays()==null||!Set.of(0,1,3,7).contains(p.leadDays())||p.timeZone()==null||p.timeZone().length()>64||!ZoneId.getAvailableZoneIds().contains(p.timeZone()))throw invalid();
        return p;
    }
    static List<Marker> markers(List<Marker> values){
        if(values==null||values.size()>MAX_MARKERS)throw invalid();Set<String> seen=new HashSet<>();
        for(Marker m:values){
            if(m==null||!key(m.eventKey())||!seen.add(m.eventKey())||m.read()==null||m.archived()==null||m.deleted()==null||m.expiresOn()==null||!LocalDate.parse(m.expiresOn()).toString().equals(m.expiresOn()))throw invalid();
        }return List.copyOf(values);
    }
    static void mutation(Mutation m){
        if(m==null||m.expectedRevision()==null||m.expectedRevision()<0||m.expectedRevision()>1_000_000_000L||m.action()==null||!ACTIONS.contains(m.action())||m.ids()==null||m.ids().size()>MAX_VISIBLE||m.ids().stream().anyMatch(id->!key(id))||new HashSet<>(m.ids()).size()!=m.ids().size())throw invalid();
        if(m.action().equals("SET_PREFERENCES")){preferences(m.preferences());if(!m.ids().isEmpty())throw invalid();}
        else if(m.preferences()!=null||m.action().equals("READ_ALL")!=m.ids().isEmpty())throw invalid();
    }
    public static void validateRequest(JsonNode root){
        if(root==null||!root.isObject()||!new HashSet<>(root.propertyNames()).equals(Set.of("expectedRevision","action","ids","preferences")))throw invalid();
        if(!root.get("expectedRevision").isIntegralNumber()||!root.get("expectedRevision").canConvertToLong()||!root.get("action").isTextual()||!root.get("ids").isArray()||root.get("ids").size()>MAX_VISIBLE)throw invalid();
        for(JsonNode id:root.get("ids"))if(!id.isTextual())throw invalid();
        JsonNode p=root.get("preferences");if(!p.isNull()){
            if(!p.isObject()||!new HashSet<>(p.propertyNames()).equals(Set.of("applications","guidedPlans","credentials","interview","progress","leadDays","timeZone")))throw invalid();
            for(String f:List.of("applications","guidedPlans","credentials","interview","progress"))if(!p.get(f).isBoolean())throw invalid();
            if(!p.get("leadDays").isIntegralNumber()||!p.get("leadDays").canConvertToInt()||!p.get("timeZone").isTextual())throw invalid();
        }
    }
    static Preferences exportPreferences(Object raw){
        try{if(!(raw instanceof Map<?,?> m))throw invalid();return preferences(new Preferences((Boolean)m.get("applications"),(Boolean)m.get("guidedPlans"),(Boolean)m.get("credentials"),(Boolean)m.get("interview"),(Boolean)m.get("progress"),(Integer)m.get("leadDays"),(String)m.get("timeZone")));}
        catch(RuntimeException e){throw unavailable();}
    }
    static List<Marker> exportMarkers(Object raw){
        try{if(!(raw instanceof List<?> list)||list.size()>MAX_MARKERS)throw invalid();List<Marker> out=new ArrayList<>();
            for(Object v:list){if(!(v instanceof Map<?,?> m))throw invalid();out.add(new Marker((String)m.get("eventKey"),(Boolean)m.get("read"),(Boolean)m.get("archived"),(Boolean)m.get("deleted"),(String)m.get("expiresOn")));}return markers(out);
        }catch(RuntimeException e){throw unavailable();}
    }
}

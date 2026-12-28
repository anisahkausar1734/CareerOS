package com.careeros.careeros_backend.service;

import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

/** Private student-confirmed exploration notes. IDs mirror the reviewed local
 * catalog; no current role mutation, external rating, hidden data or user URL. */
public final class CareerExplorerData {
    private CareerExplorerData(){}
    static final int MAX_ENTRIES=20,MAX_REFLECTION=400;
    static final Set<String> ROLES=Set.of("software-engineer","frontend-engineer","backend-engineer","fullstack-engineer","mobile-engineer","ai-ml-engineer","data-scientist","data-analyst","data-engineer","devops-engineer","cybersecurity-engineer","embedded-systems","vlsi-design","power-systems","renewable-energy","industrial-automation","mechanical-design","manufacturing-engineering","robotics","civil-structural","construction-management","environmental-engineering","process-engineering","quality-engineering","biomedical-engineering","bioinformatics","bioprocess-engineering","aerospace-engineering","materials-science","research-development","product-management","technical-writing");
    static final Set<String> PREFERENCES=Set.of("build-software","work-with-data","design-physical","work-with-electronics","investigate-research","improve-processes","plan-products","communicate-ideas","environment-sustainability");
    static final Set<String> STATUSES=Set.of("INTERESTED","EXPLORING","SHORTLISTED","ALTERNATIVE","NOT_PURSUING");
    public record Entry(String roleId,String status,Boolean activityTried,String reflection){
        @Override public String toString(){return "Career exploration entry[redacted]";}
    }
    public record SaveRequest(Long expectedRevision,List<Entry> entries,List<String> preferences){
        @Override public String toString(){return "Career exploration save[redacted]";}
    }
    public record View(long revision,List<Entry> entries,List<String> preferences){
        @Override public String toString(){return "Career exploration view[redacted]";}
    }
    static ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose reviewed career and preference IDs, supported statuses and bounded reflection text.");}
    static ResponseStatusException unavailable(){return new ResponseStatusException(HttpStatus.CONFLICT,"Saved career exploration data could not be validated. Refresh before editing.");}
    private static String reflection(String value){
        if(value==null||value.length()>MAX_REFLECTION||value.codePoints().anyMatch(c->Character.getType(c)==Character.FORMAT||c>=0xd800&&c<=0xdfff||Character.isISOControl(c)&&c!='\n'&&c!='\r'&&c!='\t'))throw invalid();
        return value.replace("\r\n","\n").replace('\r','\n').strip();
    }
    static List<Entry> entries(List<Entry> values){
        if(values==null||values.size()>MAX_ENTRIES)throw invalid();
        Set<String> ids=new HashSet<>();List<Entry> result=new ArrayList<>();
        for(Entry entry:values){
            if(entry==null||entry.roleId()==null||!ROLES.contains(entry.roleId())||!ids.add(entry.roleId())||entry.status()==null||!STATUSES.contains(entry.status())||entry.activityTried()==null)throw invalid();
            result.add(new Entry(entry.roleId(),entry.status(),entry.activityTried(),reflection(entry.reflection())));
        }
        return List.copyOf(result);
    }
    static List<String> preferences(List<String> values){
        if(values==null||values.size()>PREFERENCES.size())throw invalid();
        Set<String> seen=new HashSet<>();
        for(String value:values)if(value==null||!PREFERENCES.contains(value)||!seen.add(value))throw invalid();
        return List.copyOf(values);
    }
    public static void validateRequest(JsonNode root){
        exact(root,Set.of("expectedRevision","entries","preferences"));
        JsonNode revision=root.get("expectedRevision"),entries=root.get("entries"),preferences=root.get("preferences");
        if(!revision.isIntegralNumber()||!revision.canConvertToLong()||!entries.isArray()||entries.size()>MAX_ENTRIES||!preferences.isArray()||preferences.size()>PREFERENCES.size())throw invalid();
        for(JsonNode entry:entries){
            exact(entry,Set.of("roleId","status","activityTried","reflection"));
            if(!entry.get("roleId").isTextual()||!entry.get("status").isTextual()||!entry.get("activityTried").isBoolean()||!entry.get("reflection").isTextual())throw invalid();
        }
        for(JsonNode preference:preferences)if(!preference.isTextual())throw invalid();
    }
    private static void exact(JsonNode root,Set<String> fields){if(root==null||!root.isObject()||!new HashSet<>(root.propertyNames()).equals(fields))throw invalid();}
    /** Privacy export validates known typed nested fields rather than returning BSON. */
    static List<Entry> exportEntries(Object raw){
        try{
            if(!(raw instanceof List<?> list)||list.size()>MAX_ENTRIES)throw invalid();
            List<Entry> entries=new ArrayList<>();
            for(Object value:list){
                if(!(value instanceof Map<?,?> m)||!(m.get("roleId") instanceof String role)||!(m.get("status") instanceof String status)||!(m.get("activityTried") instanceof Boolean tried)||!(m.get("reflection") instanceof String note))throw invalid();
                entries.add(new Entry(role,status,tried,note));
            }
            return entries(entries);
        }catch(RuntimeException malformed){throw unavailable();}
    }
    static List<String> exportPreferences(Object raw){
        try{
            if(!(raw instanceof List<?> list)||list.size()>PREFERENCES.size()||!list.stream().allMatch(String.class::isInstance))throw invalid();
            return preferences(list.stream().map(String.class::cast).toList());
        }catch(RuntimeException malformed){throw unavailable();}
    }
}

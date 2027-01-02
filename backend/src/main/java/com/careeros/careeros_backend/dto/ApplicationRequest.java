package com.careeros.careeros_backend.dto;

import com.careeros.careeros_backend.model.Application;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

@Data
public class ApplicationRequest {
    private String email;
    private String company;
    private String role;
    private Boolean manualMetadataConfirmed;
    private String status;
    private String notes;
    private String listingId;
    private String listingUrl;
    private LocalDate applicationDate;
    private Long expectedRevision;
    private String opportunityType;
    private String priority;
    private LocalDate deadline;
    private String location;
    private String source;
    private Boolean archived;
    private List<Application.Task> tasks;
    private List<Application.Round> rounds;
    private Application.Offer offer;
    @lombok.ToString.Exclude private String requirements;
    @lombok.ToString.Exclude private Application.OpportunityDetails opportunityDetails;
    @lombok.ToString.Exclude private List<Application.Contact> contacts;
    @lombok.ToString.Exclude private List<Application.Communication> communications;
    @lombok.ToString.Exclude private List<Application.RoundReflection> roundReflections;
    @lombok.ToString.Exclude private Application.OfferDetails offerDetails;
    private List<String> tags;
    private Boolean pinned;
    private Integer reminderLeadDays;

    // Distinguish omitted legacy fields from explicitly cleared fields.
    @JsonIgnore private final Set<String> supplied=new HashSet<>();
    public boolean has(String field){return supplied.contains(field);}
    public boolean hasLifecycleFields(){return !supplied.isEmpty();}
    public void setOpportunityType(String v){opportunityType=v;supplied.add("opportunityType");}
    public void setPriority(String v){priority=v;supplied.add("priority");}
    public void setDeadline(LocalDate v){deadline=v;supplied.add("deadline");}
    public void setLocation(String v){location=v;supplied.add("location");}
    public void setSource(String v){source=v;supplied.add("source");}
    public void setArchived(Boolean v){archived=v;supplied.add("archived");}
    public void setTasks(List<Application.Task> v){tasks=v;supplied.add("tasks");}
    public void setRounds(List<Application.Round> v){rounds=v;supplied.add("rounds");}
    public void setOffer(Application.Offer v){offer=v;supplied.add("offer");}
    public void setRequirements(String v){requirements=v;supplied.add("requirements");}

    public void setOpportunityDetails(Application.OpportunityDetails v){opportunityDetails=v;supplied.add("opportunityDetails");}
    public void setContacts(List<Application.Contact> v){contacts=v;supplied.add("contacts");}
    public void setCommunications(List<Application.Communication> v){communications=v;supplied.add("communications");}
    public void setRoundReflections(List<Application.RoundReflection> v){roundReflections=v;supplied.add("roundReflections");}
    public void setOfferDetails(Application.OfferDetails v){offerDetails=v;supplied.add("offerDetails");}
    public void setTags(List<String> v){tags=v;supplied.add("tags");}
    public void setPinned(Boolean v){pinned=v;supplied.add("pinned");}
    public void setReminderLeadDays(Integer v){reminderLeadDays=v;supplied.add("reminderLeadDays");}
    public boolean hasAdvancedDetails(){return Set.of("opportunityDetails","contacts","communications","roundReflections","offerDetails").stream().anyMatch(this::has);}

    private static final Set<String> STRINGS=Set.of("email","company","role","status","notes","listingId","listingUrl","opportunityType","priority","location","source","requirements");
    private static final Set<String> DATES=Set.of("applicationDate","deadline");
    private static final Set<String> OTHERS=Set.of("expectedRevision","manualMetadataConfirmed","archived","tasks","rounds","offer","opportunityDetails","contacts","communications","roundReflections","offerDetails","tags","pinned","reminderLeadDays");

    /** Exact inbound lifecycle schema: no owner/history/revision mass assignment,
     * no type coercion, unknown nested fields or raw provider/PII payloads. */
    public static void validateJsonShape(JsonNode root){
        if(root==null||!root.isObject())throw invalid();
        for(String key:root.propertyNames()){
            JsonNode v=root.get(key);
            if(STRINGS.contains(key)||DATES.contains(key)){text(v,true);continue;}
            if(!OTHERS.contains(key))throw invalid();
            if(v.isNull())continue;
            switch(key){
                case "expectedRevision" -> {if(!v.isIntegralNumber()||!v.canConvertToLong())throw invalid();}
                case "archived","pinned","manualMetadataConfirmed" -> {if(!v.isBoolean())throw invalid();}
                case "reminderLeadDays" -> {if(!v.isIntegralNumber()||!v.canConvertToInt())throw invalid();}
                case "tags" -> {if(!v.isArray()||v.size()>10)throw invalid();for(JsonNode item:v)text(item,false);}
                case "tasks" -> {if(!v.isArray())throw invalid();for(JsonNode item:v)task(item);}
                case "rounds" -> {if(!v.isArray())throw invalid();for(JsonNode item:v)round(item);}
                case "offer" -> offer(v);
                case "opportunityDetails" -> typed(v,Set.of("category","workMode","arrangement","department","requisitionId","duration","startDate","endDate","academicCompatibility","academicRequirements","additionalInformation"),Set.of("weeklyHours"),Set.of(),Set.of());
                case "contacts" -> list(v,10,Set.of("id","name","role","organization","email","profileUrl","notes"),Set.of(),Set.of("id","name"));
                case "communications" -> list(v,30,Set.of("id","date","channel","subject","summary","contactId","followUpDate"),Set.of("followUpDone","responseRecorded"),Set.of("id","date","channel","subject"));
                case "roundReflections" -> list(v,20,Set.of("id","roundId","recordedDate","topics","workedWell","improve","feedback","feedbackSource"),Set.of(),Set.of("id","recordedDate"));
                case "offerDetails" -> typed(v,Set.of("amount","currency","period","basis","status","receivedDate","fixedPay","variablePay","benefits","workConditions","learningMentorship","joiningConditions"),Set.of(),Set.of(),Set.of());
                default -> throw invalid();
            }
        }
    }
    private static void keys(JsonNode node,Set<String> allowed,Set<String> required){
        if(node==null||!node.isObject())throw invalid();
        for(String key:node.propertyNames())if(!allowed.contains(key))throw invalid();
        for(String key:required)if(node.get(key)==null||node.get(key).isNull())throw invalid();
    }
    private static void text(JsonNode node,boolean optional){if(node==null||node.isNull()){if(!optional)throw invalid();}else if(!node.isTextual())throw invalid();}
    private static void task(JsonNode node){
        keys(node,Set.of("id","title","dueDate","completed"),Set.of("id","title","completed"));
        text(node.get("id"),false);text(node.get("title"),false);text(node.get("dueDate"),true);
        if(!node.get("completed").isBoolean())throw invalid();
    }
    private static void round(JsonNode node){
        keys(node,Set.of("id","title","type","date","status","notes"),Set.of("id","title","type","status"));
        for(String k:List.of("id","title","type","status"))text(node.get(k),false);
        text(node.get("date"),true);text(node.get("notes"),true);
    }
    private static void offer(JsonNode node){
        keys(node,Set.of("compensation","decisionDeadline","joiningDate","terms"),Set.of());
        for(String k:List.of("compensation","decisionDeadline","joiningDate","terms"))text(node.get(k),true);
    }
    private static void list(JsonNode v,int limit,Set<String> strings,Set<String> booleans,Set<String> required){
        if(!v.isArray()||v.size()>limit)throw invalid();
        for(JsonNode item:v)typed(item,strings,Set.of(),booleans,required);
    }
    private static void typed(JsonNode v,Set<String> strings,Set<String> integers,Set<String> booleans,Set<String> required){
        Set<String> allowed=new HashSet<>(strings);allowed.addAll(integers);allowed.addAll(booleans);keys(v,allowed,required);
        for(String key:strings)text(v.get(key),!required.contains(key));
        for(String key:integers){JsonNode n=v.get(key);if(n!=null&&!n.isNull()&&(!n.isIntegralNumber()||!n.canConvertToInt()))throw invalid();}
        for(String key:booleans){JsonNode n=v.get(key);if(n!=null&&!n.isNull()&&!n.isBoolean())throw invalid();}
    }
    private static ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Check the submitted tracker fields.");}
}

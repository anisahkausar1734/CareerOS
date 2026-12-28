package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Application;
import com.careeros.careeros_backend.dto.ApplicationRequest;
import java.time.*;
import java.util.*;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.web.server.ResponseStatusException;

/** Bounded private student-entered tracker data. No recruitment claims, contact
 * verification, outbound messaging, salary calculation, or provider ingestion. */
final class ApplicationAdvancedDetails {
    private ApplicationAdvancedDetails(){}
    static final Set<String> FIELDS=Set.of("opportunityDetails","contacts","communications","roundReflections","offerDetails");
    private static final Set<String> FEEDBACK=Set.of("STUDENT","EMPLOYER","OTHER","UNKNOWN");
    private static final Set<String> PERIOD=Set.of("MONTH","YEAR","TOTAL","HOUR","DAY","WEEK","OTHER","UNKNOWN");
    private static final Set<String> BASIS=Set.of("STIPEND","FIXED","CTC","TOTAL","BASE","OTHER","UNKNOWN");
    private static final Set<String> OFFER_STATUS=Set.of("RECEIVED","CONSIDERING","ACCEPTED","DECLINED","EXPIRED","WITHDRAWN","UNKNOWN");
    static void initialize(Application row,ApplicationRequest input){
        if(input.has("opportunityDetails"))row.setOpportunityDetails(opportunity(input.getOpportunityDetails()));
        if(input.has("contacts"))row.setContacts(contacts(input.getContacts()));
        if(input.has("communications"))row.setCommunications(communications(input.getCommunications()));
        if(input.has("roundReflections"))row.setRoundReflections(reflections(input.getRoundReflections()));
        if(input.has("offerDetails"))row.setOfferDetails(offer(input.getOfferDetails()));
        links(row.getContacts(),row.getCommunications(),row.getRounds(),row.getRoundReflections());
    }
    static void apply(Application row,ApplicationRequest input,Update update){
        List<Application.Contact> contacts=input.has("contacts")?contacts(input.getContacts()):row.getContacts();
        List<Application.Communication> communications=input.has("communications")?communications(input.getCommunications()):row.getCommunications();
        List<Application.RoundReflection> reflections=input.has("roundReflections")?reflections(input.getRoundReflections()):row.getRoundReflections();
        List<Application.Round> rounds=input.has("rounds")?ApplicationLifecycle.rounds(input.getRounds()):row.getRounds();
        if(input.has("contacts")||input.has("communications")||input.has("rounds")||input.has("roundReflections"))links(contacts,communications,rounds,reflections);
        if(input.has("opportunityDetails"))update.set("opportunityDetails",opportunity(input.getOpportunityDetails()));
        if(input.has("contacts"))update.set("contacts",contacts);
        if(input.has("communications"))update.set("communications",communications);
        if(input.has("roundReflections"))update.set("roundReflections",reflections);
        if(input.has("offerDetails"))update.set("offerDetails",offer(input.getOfferDetails()));
    }
    private static String line(String raw,int max){return ApplicationLifecycle.line(raw,max,false);}
    private static String text(String raw,int max){return ApplicationLifecycle.multiline(raw,max);}
    private static LocalDate date(LocalDate raw){return ApplicationLifecycle.date(raw);}
    private static LocalDate eventDate(LocalDate raw){
        LocalDate value=date(raw);
        if(value!=null&&value.isAfter(LocalDate.now(ZoneId.of("Asia/Kolkata"))))throw bad("Recorded event date cannot be in the future (India).");
        return value;
    }
    private static LocalDate requiredDate(LocalDate raw){if(raw==null)throw bad("Enter a date for this tracker record.");return eventDate(raw);}
    private static String required(String raw,int max){return ApplicationLifecycle.line(raw,max,true);}
    private static String optionalId(String raw){return raw==null?null:ApplicationLifecycle.id(raw);}
    private static String choice(String raw,Set<String> allowed){String n=line(raw,30);return n==null?null:ApplicationLifecycle.choice(n,allowed);}
    private static String email(String raw){
        String s=line(raw,254);
        if(s!=null&&!AuthInputPolicy.validEmail(s.toLowerCase(Locale.ROOT)))throw bad("Contact email must have a valid address format.");
        return s;
    }
    private static String link(String raw){
        String s=line(raw,500);return s==null?null:PrivateRecordValidation.https(s,"Contact profile URL");
    }
    private static String decimal(String raw){
        String s=line(raw,17);if(s!=null&&!s.matches("[0-9]{1,14}(?:\\.[0-9]{1,2})?"))throw bad("Offer amounts must be nonnegative decimal strings with up to two fractional digits.");return s;
    }
    private static String currencyValue(String raw){
        String s=line(raw,3);if(s!=null&&!s.matches("[A-Z]{3}"))throw bad("Use a three-letter uppercase currency code or leave it blank.");return s;
    }
    private static boolean allNull(Object... values){return Arrays.stream(values).allMatch(Objects::isNull);}
    private static Application.OpportunityDetails opportunity(Application.OpportunityDetails x){
        if(x==null)return null;
        LocalDate start=date(x.startDate()),end=date(x.endDate());Integer weekly=x.weeklyHours();
        if(start!=null&&end!=null&&end.isBefore(start))throw bad("Opportunity end date cannot precede start date.");
        if(weekly!=null&&(weekly<0||weekly>168))throw bad("Weekly hours must be between 0 and 168.");
        var n=new Application.OpportunityDetails(line(x.category(),80),line(x.workMode(),40),line(x.arrangement(),80),line(x.department(),150),
            line(x.requisitionId(),100),line(x.duration(),100),start,end,weekly,text(x.academicCompatibility(),300),text(x.academicRequirements(),1000),text(x.additionalInformation(),1500));
        return allNull(n.category(),n.workMode(),n.arrangement(),n.department(),n.requisitionId(),n.duration(),n.startDate(),n.endDate(),n.weeklyHours(),n.academicCompatibility(),n.academicRequirements(),n.additionalInformation())?null:n;
    }
    private static Application.OfferDetails offer(Application.OfferDetails x){
        if(x==null)return null;
        var n=new Application.OfferDetails(decimal(x.amount()),currencyValue(x.currency()),choice(x.period(),PERIOD),choice(x.basis(),BASIS),choice(x.status(),OFFER_STATUS),eventDate(x.receivedDate()),decimal(x.fixedPay()),decimal(x.variablePay()),text(x.benefits(),1000),text(x.workConditions(),1000),text(x.learningMentorship(),1000),text(x.joiningConditions(),1000));
        return allNull(n.amount(),n.currency(),n.period(),n.basis(),n.status(),n.receivedDate(),n.fixedPay(),n.variablePay(),n.benefits(),n.workConditions(),n.learningMentorship(),n.joiningConditions())?null:n;
    }
    private static List<Application.Contact> contacts(List<Application.Contact> values){
        if(values==null)return List.of();if(values.size()>10)throw bad("At most 10 contacts per application.");
        Set<String> ids=new HashSet<>();List<Application.Contact> out=new ArrayList<>();
        for(var c:values){if(c==null||!ids.add(ApplicationLifecycle.id(c.id())))throw bad("Check contact identifiers.");
            out.add(new Application.Contact(c.id(),required(c.name(),120),line(c.role(),100),line(c.organization(),150),email(c.email()),link(c.profileUrl()),text(c.notes(),500)));
        }return List.copyOf(out);
    }
    private static List<Application.Communication> communications(List<Application.Communication> values){
        if(values==null)return List.of();if(values.size()>30)throw bad("At most 30 communications per application.");
        Set<String> ids=new HashSet<>();List<Application.Communication> out=new ArrayList<>();
        for(var c:values){if(c==null||!ids.add(ApplicationLifecycle.id(c.id())))throw bad("Check communication identifiers.");
            LocalDate recorded=requiredDate(c.date()),followUp=date(c.followUpDate());boolean done=Boolean.TRUE.equals(c.followUpDone());
            if(followUp!=null&&followUp.isBefore(recorded)||done&&followUp==null)throw bad("Check the follow-up date and completion.");
            out.add(new Application.Communication(c.id(),recorded,required(c.channel(),50),required(c.subject(),160),text(c.summary(),600),optionalId(c.contactId()),followUp,done,Boolean.TRUE.equals(c.responseRecorded())));
        }return List.copyOf(out);
    }
    private static List<Application.RoundReflection> reflections(List<Application.RoundReflection> values){
        if(values==null)return List.of();if(values.size()>20)throw bad("At most 20 round reflections per application.");
        Set<String> ids=new HashSet<>();List<Application.RoundReflection> out=new ArrayList<>();
        for(var r:values){if(r==null||!ids.add(ApplicationLifecycle.id(r.id())))throw bad("Check reflection identifiers.");
            out.add(new Application.RoundReflection(r.id(),optionalId(r.roundId()),requiredDate(r.recordedDate()),text(r.topics(),500),text(r.workedWell(),1000),text(r.improve(),1000),text(r.feedback(),1000),choice(r.feedbackSource(),FEEDBACK)));
        }return List.copyOf(out);
    }
    private static void links(List<Application.Contact> contacts,List<Application.Communication> communications,List<Application.Round> rounds,List<Application.RoundReflection> reflections){
        Set<String> contactIds=new HashSet<>(),roundIds=new HashSet<>();
        if(contacts!=null)for(var c:contacts)if(c!=null)contactIds.add(c.id());
        if(rounds!=null)for(var r:rounds)if(r!=null)roundIds.add(r.id());
        if(communications!=null)for(var c:communications)if(c!=null&&c.contactId()!=null&&!contactIds.contains(c.contactId()))throw bad("Choose an existing contact or explicitly clear that communication's contact before removing it.");
        if(reflections!=null)for(var r:reflections)if(r!=null&&r.roundId()!=null&&!roundIds.contains(r.roundId()))throw bad("Choose an existing round or explicitly clear that reflection's round before removing it.");
    }
    private static ResponseStatusException bad(String message){return PrivateRecordValidation.bad(message);}
    // Explicit export fields. Re-validate each bounded value; omit unknown
    // nested keys, raw provider documents, unmanaged dates and malformed data.
    private static final Map<String,Map<String,Integer>> LINES=Map.of(
        "opportunityDetails",Map.of("category",80,"workMode",40,"arrangement",80,"department",150,"requisitionId",100,"duration",100),
        "contacts",Map.of("name",120,"role",100,"organization",150),
        "communications",Map.of("channel",50,"subject",160),
        "roundReflections",Map.of(),"offerDetails",Map.of());
    private static final Map<String,Map<String,Integer>> TEXTS=Map.of(
        "opportunityDetails",Map.of("academicCompatibility",300,"academicRequirements",1000,"additionalInformation",1500),
        "contacts",Map.of("notes",500),"communications",Map.of("summary",600),
        "roundReflections",Map.of("topics",500,"workedWell",1000,"improve",1000,"feedback",1000),
        "offerDetails",Map.of("benefits",1000,"workConditions",1000,"learningMentorship",1000,"joiningConditions",1000));
    private static final Map<String,List<String>> DATES=Map.of("opportunityDetails",List.of("startDate","endDate"),"contacts",List.of(),"communications",List.of("date","followUpDate"),"roundReflections",List.of("recordedDate"),"offerDetails",List.of("receivedDate"));
    static Object export(String field,Object raw){
        if(!FIELDS.contains(field))return null;
        int cap=switch(field){case "contacts"->10;case "communications"->30;case "roundReflections"->20;default->0;};
        if(cap==0)return raw instanceof Map<?,?> map?project(field,map):null;
        if(!(raw instanceof List<?> list)||list.size()>cap)return null;
        List<Map<String,Object>> out=new ArrayList<>();for(Object item:list)if(item instanceof Map<?,?> map){Map<String,Object> safe=project(field,map);if(safe!=null)out.add(safe);}return out;
    }
    private static Map<String,Object> project(String field,Map<?,?> raw){
        try{
            var out=new LinkedHashMap<String,Object>();
            if(Set.of("contacts","communications","roundReflections").contains(field)){
                if(!(raw.get("id") instanceof String id))return null;out.put("id",ApplicationLifecycle.id(id));
            }
            LINES.get(field).forEach((k,m)->putString(out,k,raw.get(k),m,false));
            TEXTS.get(field).forEach((k,m)->putString(out,k,raw.get(k),m,true));
            for(String k:DATES.get(field)){Object v=raw.get(k);if(v instanceof LocalDate d)out.put(k,date(d));else if(v instanceof Date d){date(d.toInstant().atZone(ZoneId.systemDefault()).toLocalDate());out.put(k,d);}else if(v instanceof String s&&s.length()==10)out.put(k,date(LocalDate.parse(s)).toString());}
            switch(field){
                case "opportunityDetails" -> {Object n=raw.get("weeklyHours");if(n instanceof Number v&&v.doubleValue()==v.intValue()&&v.intValue()>=0&&v.intValue()<=168)out.put("weeklyHours",v.intValue());}
                case "contacts" -> {if(!out.containsKey("name"))return null;put(out,"email",email(string(raw.get("email"))));put(out,"profileUrl",link(string(raw.get("profileUrl"))));}
                case "communications" -> {if(!out.containsKey("date")||!out.containsKey("channel")||!out.containsKey("subject"))return null;put(out,"contactId",optionalId(string(raw.get("contactId"))));for(String k:List.of("followUpDone","responseRecorded"))if(raw.get(k) instanceof Boolean b)out.put(k,b);}
                case "roundReflections" -> {if(!out.containsKey("recordedDate"))return null;put(out,"roundId",optionalId(string(raw.get("roundId"))));put(out,"feedbackSource",choice(string(raw.get("feedbackSource")),FEEDBACK));}
                case "offerDetails" -> {for(String k:List.of("amount","fixedPay","variablePay"))put(out,k,decimal(string(raw.get(k))));put(out,"currency",currencyValue(string(raw.get("currency"))));put(out,"period",choice(string(raw.get("period")),PERIOD));put(out,"basis",choice(string(raw.get("basis")),BASIS));put(out,"status",choice(string(raw.get("status")),OFFER_STATUS));}
                default -> {return null;}
            }
            return out;
        }catch(RuntimeException malformed){return null;}
    }
    private static String string(Object v){return v instanceof String s?s:null;}
    private static void put(Map<String,Object> out,String key,Object value){if(value!=null)out.put(key,value);}
    private static void putString(Map<String,Object> out,String key,Object value,int max,boolean multiline){put(out,key,multiline?text(string(value),max):line(string(value),max));}
}

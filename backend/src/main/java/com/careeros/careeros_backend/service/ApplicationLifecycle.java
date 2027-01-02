package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.ApplicationRequest;
import com.careeros.careeros_backend.model.Application;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.data.mongodb.core.query.Update;

/** Bounded student-entered lifecycle fields. No employer inference, external
 * provider, notification, document association or fabricated migration. */
final class ApplicationLifecycle {
    private ApplicationLifecycle(){}
    static final Set<String> STATUSES=Set.of("SAVED","INTERESTED","EXPLORING","PREPARING","READY","APPLIED","PENDING","UNDER_REVIEW","SHORTLISTED","ASSESSMENT","ASSESSMENT_COMPLETED","INTERVIEW","INTERVIEW_IN_PROGRESS","INTERVIEW_COMPLETED","FINAL_DECISION","OFFER","WAITLISTED","ON_HOLD","REJECTED","WITHDRAWN","EXPIRED","CLOSED","ACCEPTED","DECLINED","OFFER_EXPIRED","OFFER_WITHDRAWN","PRE_JOINING","JOINED","INTERNSHIP_IN_PROGRESS","INTERNSHIP_COMPLETED","PPO");
    static final Set<String> TYPES=Set.of("INTERNSHIP","JOB","OTHER"),PRIORITIES=Set.of("HIGH","MEDIUM","LOW");
    static final Set<String> ROUND_TYPES=Set.of("SCREENING","ONLINE_ASSESSMENT","TECHNICAL","HR","MANAGERIAL","GROUP_DISCUSSION","CASE_STUDY","OTHER","RESUME_SCREENING","APPLICATION_SCREENING","ACADEMIC_SCREENING","APTITUDE_ASSESSMENT","LOGICAL_REASONING","CODING_ASSESSMENT","TECHNICAL_ASSESSMENT","TAKE_HOME_ASSIGNMENT","TECHNICAL_PRESENTATION","PORTFOLIO_REVIEW","RESEARCH_PRESENTATION","LABORATORY_ASSESSMENT","TECHNICAL_INTERVIEW","MANAGERIAL_INTERVIEW","HR_INTERVIEW","BEHAVIORAL_INTERVIEW","FINAL_INTERVIEW","DOCUMENT_VERIFICATION","CUSTOM");
    static final Set<String> ROUND_STATUSES=Set.of("PLANNED","SCHEDULED","COMPLETED","PASSED","FAILED","CANCELLED","PENDING","NOT_SCHEDULED","RESCHEDULED","IN_PROGRESS","CLEARED","NOT_CLEARED","AWAITING_RESULT","SKIPPED");
    static final int MAX_TASKS=30,MAX_ROUNDS=20,MAX_HISTORY=100;
    static final long MAX_REVISION=1_000_000_000L;
    private static final LocalDate EARLIEST=LocalDate.of(1900,1,1),LATEST=LocalDate.of(2100,12,31);

    static long revision(Application a){Long r=a.getRevision();if(r==null)return 0;if(r<1||r>MAX_REVISION)throw stale();return r;}
    static long expected(Application a,Long expected,boolean required){
        long actual=revision(a);
        if(expected==null){if(required)throw PrivateRecordValidation.bad("Refresh the application and include its revision.");}
        else if(expected<0||expected>MAX_REVISION)throw PrivateRecordValidation.bad("Invalid application revision.");
        else if(expected!=actual)throw stale();
        return actual;
    }
    static ResponseStatusException stale(){return new ResponseStatusException(HttpStatus.CONFLICT,"Application changed. Refresh before editing again.");}
    static String status(String value){return PrivateRecordValidation.status(value,STATUSES);}
    static String choice(String raw,Set<String> allowed){return raw==null?null:PrivateRecordValidation.status(raw,allowed);}
    static LocalDate date(LocalDate value){
        if(value!=null&&(value.isBefore(EARLIEST)||value.isAfter(LATEST)))throw PrivateRecordValidation.bad("Use a date from 1900 through 2100.");
        return value;
    }
    private static String rawText(String raw,int max,boolean multiline){
        if(raw==null)return null;
        if(raw.length()>max||raw.codePoints().anyMatch(c->Character.getType(c)==Character.FORMAT||(c>=0xD800&&c<=0xDFFF)||
            Character.isISOControl(c)&&!(multiline&&(c=='\n'||c=='\r'||c=='\t'))))throw PrivateRecordValidation.bad("Check tracker field lengths and characters.");
        return raw.isBlank()?null:raw.strip();
    }
    static String line(String raw,int max,boolean required){String v=rawText(raw,max,false);if(required&&v==null)throw PrivateRecordValidation.bad("Enter a title.");return v;}
    static String label(String raw,int max,boolean required){
        String value=line(raw,max,required);
        if(value!=null&&value.codePoints().noneMatch(Character::isLetterOrDigit))throw PrivateRecordValidation.bad("Enter a label containing a letter or digit.");
        return value;
    }
    static String multiline(String raw,int max){return rawText(raw,max,true);}
    static String id(String value){if(value==null||!value.matches("[A-Za-z0-9_-]{1,64}"))throw PrivateRecordValidation.bad("Invalid tracker detail identifier.");return value;}
    static List<Application.Task> tasks(List<Application.Task> values){
        if(values==null)return List.of();
        if(values.size()>MAX_TASKS)throw PrivateRecordValidation.bad("At most 30 application tasks.");
        Set<String> ids=new HashSet<>();List<Application.Task> out=new ArrayList<>();
        for(var t:values){
            if(t==null||t.completed()==null||!ids.add(id(t.id())))throw PrivateRecordValidation.bad("Check task details and duplicate IDs.");
            out.add(new Application.Task(t.id(),label(t.title(),160,true),date(t.dueDate()),t.completed()));
        }
        return List.copyOf(out);
    }
    static List<Application.Round> rounds(List<Application.Round> values){
        if(values==null)return List.of();
        if(values.size()>MAX_ROUNDS)throw PrivateRecordValidation.bad("At most 20 recruitment rounds.");
        Set<String> ids=new HashSet<>();List<Application.Round> out=new ArrayList<>();
        for(var r:values){
            if(r==null||!ids.add(id(r.id())))throw PrivateRecordValidation.bad("Check round details and duplicate IDs.");
            out.add(new Application.Round(r.id(),label(r.title(),160,true),PrivateRecordValidation.status(r.type(),ROUND_TYPES),
                date(r.date()),PrivateRecordValidation.status(r.status(),ROUND_STATUSES),multiline(r.notes(),1000)));
        }
        return List.copyOf(out);
    }
    static Application.Offer offer(Application.Offer value){
        if(value==null)return null;
        String compensation=line(value.compensation(),120,false),terms=multiline(value.terms(),2000);
        LocalDate deadline=date(value.decisionDeadline()),joining=date(value.joiningDate());
        if(compensation==null&&terms==null&&deadline==null&&joining==null)return null;
        return new Application.Offer(compensation,deadline,joining,terms);
    }
    static void initialize(Application row,ApplicationRequest input){
        if(input.getExpectedRevision()!=null)throw PrivateRecordValidation.bad("A new record does not accept a revision.");
        row.setOpportunityType(choice(input.getOpportunityType(),TYPES));row.setPriority(choice(input.getPriority(),PRIORITIES));
        row.setDeadline(date(input.getDeadline()));row.setLocation(OpportunityManualInputQuality.label(input.getLocation(),"Location",false,Boolean.TRUE.equals(input.getManualMetadataConfirmed())));row.setSource(label(input.getSource(),100,false));
        row.setArchived(Boolean.TRUE.equals(input.getArchived()));row.setTasks(tasks(input.getTasks()));row.setRounds(rounds(input.getRounds()));row.setOffer(offer(input.getOffer()));
        row.setRequirements(OpportunityManualInputQuality.requirements(input.getRequirements()));
        if(input.has("tags"))row.setTags(tags(input.getTags()));
        if(input.has("pinned"))row.setPinned(Boolean.TRUE.equals(input.getPinned()));
        if(input.has("reminderLeadDays"))row.setReminderLeadDays(reminderLeadDays(input.getReminderLeadDays()));
        row.setRevision(1L);row.setStatusHistory(List.of(new Application.StatusTransition(null,row.getStatus(),Instant.now())));
    }
    static void applyLifecycle(ApplicationRequest input,Update changes){
        if(input.has("opportunityType"))changes.set("opportunityType",choice(input.getOpportunityType(),TYPES));
        if(input.has("priority"))changes.set("priority",choice(input.getPriority(),PRIORITIES));
        if(input.has("deadline"))changes.set("deadline",date(input.getDeadline()));
        if(input.has("location"))changes.set("location",OpportunityManualInputQuality.label(input.getLocation(),"Location",false,Boolean.TRUE.equals(input.getManualMetadataConfirmed())));
        if(input.has("source"))changes.set("source",label(input.getSource(),100,false));
        if(input.has("archived"))changes.set("archived",Boolean.TRUE.equals(input.getArchived()));
        if(input.has("tasks"))changes.set("tasks",tasks(input.getTasks()));
        if(input.has("rounds"))changes.set("rounds",rounds(input.getRounds()));
        if(input.has("offer"))changes.set("offer",offer(input.getOffer()));
        if(input.has("requirements"))changes.set("requirements",OpportunityManualInputQuality.requirements(input.getRequirements()));
        if(input.has("tags"))changes.set("tags",tags(input.getTags()));
        if(input.has("pinned"))changes.set("pinned",Boolean.TRUE.equals(input.getPinned()));
        if(input.has("reminderLeadDays"))changes.set("reminderLeadDays",reminderLeadDays(input.getReminderLeadDays()));
    }
    static List<String> tags(List<String> raw){
        if(raw==null)return List.of();
        if(raw.size()>10)throw PrivateRecordValidation.bad("At most 10 tracker tags.");
        Set<String> seen=new HashSet<>();List<String> result=new ArrayList<>();
        for(String value:raw){
            if(value==null||value.codePoints().anyMatch(c->Character.isISOControl(c)||Character.getType(c)==Character.FORMAT||(c>=0xD800&&c<=0xDFFF)))
                throw PrivateRecordValidation.bad("Enter tracker tags without control characters.");
            String tag=value.strip();
            if(tag.isEmpty()||tag.length()>40||!seen.add(tag.toLowerCase(Locale.ROOT)))
                throw PrivateRecordValidation.bad("Use unique tags with 1 to 40 characters each.");
            result.add(tag);
        }
        return List.copyOf(result);
    }
    static Integer reminderLeadDays(Integer value){
        if(value!=null&&(value<0||value>30))throw PrivateRecordValidation.bad("Reminder lead time must be 0 to 30 days.");
        return value;
    }
    static Object exportOrganization(String field,Object raw){
        try{
            if("pinned".equals(field))return raw instanceof Boolean b?b:null;
            if("reminderLeadDays".equals(field))return raw instanceof Number n&&n.doubleValue()==n.intValue()?reminderLeadDays(n.intValue()):null;
            if("tags".equals(field)&&raw instanceof List<?> values){
                if(values.size()>10||values.stream().anyMatch(v->!(v instanceof String)))return null;
                return tags(values.stream().map(String.class::cast).toList());
            }
        }catch(RuntimeException invalid){return null;}
        return null;
    }
    private static String exportText(Object raw,int max,boolean multiline){
        if(!(raw instanceof String value))return null;
        try{return rawText(value,max,multiline);}catch(RuntimeException invalid){return null;}
    }
    private static Object exportDate(Object raw,boolean timestamp){
        try{
            if(timestamp){
                if(raw instanceof Instant i)return i;
                if(raw instanceof Date d)return d;
                if(raw instanceof String s&&s.length()<=50)return Instant.parse(s).toString();
                return null;
            }
            if(raw instanceof LocalDate d)return date(d);
            if(raw instanceof Date d){date(d.toInstant().atOffset(ZoneOffset.UTC).toLocalDate());return d;}
            if(raw instanceof String s&&s.length()<=10)return date(LocalDate.parse(s)).toString();
        }catch(RuntimeException invalid){return null;}
        return null;
    }
    private static void put(Map<String,Object> out,String key,Object value){if(value!=null)out.put(key,value);}
    private static String exportEnum(Object raw,Set<String> allowed){return raw instanceof String s&&allowed.contains(s)?s:null;}
    /** Export only reviewed nested fields and bounded valid shapes. Unknown
     * raw nested values are never serialized into the account export. */
    static Object exportNested(String field,Object raw){
        if(field.equals("offer")){
            if(!(raw instanceof Map<?,?> map))return null;
            var out=new LinkedHashMap<String,Object>();put(out,"compensation",exportText(map.get("compensation"),120,false));
            put(out,"decisionDeadline",exportDate(map.get("decisionDeadline"),false));put(out,"joiningDate",exportDate(map.get("joiningDate"),false));
            put(out,"terms",exportText(map.get("terms"),2000,true));return out;
        }
        int cap=switch(field){case "tasks"->MAX_TASKS;case "rounds"->MAX_ROUNDS;case "statusHistory"->MAX_HISTORY;default->0;};
        if(!(raw instanceof List<?> list)||list.size()>cap||cap==0)return null;
        List<Map<String,Object>> result=new ArrayList<>();
        for(Object item:list){
            if(!(item instanceof Map<?,?> map))continue;
            var out=new LinkedHashMap<String,Object>();
            if(field.equals("statusHistory")){
                String to=exportEnum(map.get("to"),STATUSES);Object at=exportDate(map.get("at"),true);
                if(to==null||at==null)continue;
                out.put("from",exportEnum(map.get("from"),STATUSES));out.put("to",to);out.put("at",at);
            }else{
                String id=map.get("id") instanceof String s&&s.matches("[A-Za-z0-9_-]{1,64}")?s:null;
                String title=exportText(map.get("title"),160,false);if(id==null||title==null)continue;
                out.put("id",id);out.put("title",title);
                if(field.equals("tasks")){
                    if(!(map.get("completed") instanceof Boolean done))continue;
                    out.put("completed",done);put(out,"dueDate",exportDate(map.get("dueDate"),false));
                }else{
                    String type=exportEnum(map.get("type"),ROUND_TYPES),status=exportEnum(map.get("status"),ROUND_STATUSES);
                    if(type==null||status==null)continue;
                    out.put("type",type);out.put("status",status);put(out,"date",exportDate(map.get("date"),false));put(out,"notes",exportText(map.get("notes"),1000,true));
                }
            }
            result.add(out);
        }
        return result;
    }
    static void recordTransition(Application previous,String next,Update update){
        if(Objects.equals(previous.getStatus(),next))return;
        List<Application.StatusTransition> history=previous.getStatusHistory()==null?List.of():previous.getStatusHistory();
        if(history.size()>=MAX_HISTORY||history.stream().anyMatch(Objects::isNull))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Status history limit reached. No changes saved.");
        var changed=new ArrayList<>(history);
        // A legacy unknown status is not invented as a known prior stage.
        String old=STATUSES.contains(previous.getStatus()==null?"":previous.getStatus())?previous.getStatus():null;
        changed.add(new Application.StatusTransition(old,next,Instant.now()));
        update.set("statusHistory",List.copyOf(changed));
    }
}

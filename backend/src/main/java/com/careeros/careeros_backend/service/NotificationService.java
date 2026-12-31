package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import java.time.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static com.careeros.careeros_backend.service.NotificationData.*;

/** On-demand source observations. Only preferences and state markers persist;
 * no provider requests, background scheduling or copies of private source text. */
@Service @RequiredArgsConstructor
public class NotificationService {
    private final CentralAiPolicy policy;
    private final MongoTemplate mongo;
    private final UserRepository users;
    private final ApplicationService applications;
    private final GuidedPlanService guided;
    private final ProfessionalRecordsService credentials;
    private final InterviewPracticeService interviews;
    private final LocalProgressObservationService progress;
    private static final Set<String> ACTIVE_DEADLINE=Set.of("SAVED","INTERESTED","EXPLORING","PREPARING","READY");
    private static final Set<String> INACTIVE=Set.of("REJECTED","WITHDRAWN","EXPIRED","CLOSED","DECLINED","OFFER_EXPIRED","OFFER_WITHDRAWN","JOINED","INTERNSHIP_COMPLETED");
    private static final Set<String> ROUND_OPEN=Set.of("PLANNED","SCHEDULED","RESCHEDULED","IN_PROGRESS","PENDING");
    private static final Set<String> ASSESSMENT=Set.of("ONLINE_ASSESSMENT","APTITUDE_ASSESSMENT","LOGICAL_REASONING","CODING_ASSESSMENT","TECHNICAL_ASSESSMENT","TAKE_HOME_ASSIGNMENT","LABORATORY_ASSESSMENT");
    private void privateWorkspace(OwnerScope.Identity owner){if(!policy.privateWorkspaceRelease(owner.email()))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Private notifications are only available in a reviewed private workspace.");}
    private static ResponseStatusException conflict(){return new ResponseStatusException(HttpStatus.CONFLICT,"Notification state or source changed. Refresh before editing.");}
    private void fresh(OwnerScope.Identity owner){if(users.findById(owner.accountId()).filter(owner::matches).isEmpty())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Verified account changed. Sign in again.");}
    private static String id(OwnerScope.Identity owner){return "notifications:"+owner.accountId();}
    private static Query scope(OwnerScope.Identity owner){return Query.query(Criteria.where("_id").is(id(owner)).and("email").is(owner.email()).and("ownerAccountId").is(owner.accountId()));}
    private static NotificationStateRecord checked(OwnerScope.Identity owner,NotificationStateRecord r){
        try{if(r==null||!id(owner).equals(r.getId())||!owner.email().equals(r.getEmail())||!owner.accountId().equals(r.getOwnerAccountId())||r.getRevision()==null||r.getRevision()<1||r.getRevision()>1_000_000_000L)throw unavailable();preferences(r.getPreferences());markers(r.getMarkers());return r;}
        catch(RuntimeException e){throw unavailable();}
    }
    private NotificationStateRecord load(OwnerScope.Identity owner){var row=mongo.findOne(scope(owner),NotificationStateRecord.class);return row==null?null:checked(owner,row);}
    private static String hash(String raw){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException();}
    }
    private static boolean sourceId(String x){return x!=null&&x.matches("[A-Za-z0-9_-]{1,128}");}
    private record Event(String id,String category,String kind,String title,String message,String priority,LocalDate due,Instant occurred,String path,String recordId,LocalDate expires){}
    private record Observed(Instant now,LocalDate today,List<Event> events,List<String> unavailable,boolean truncated){}
    private static class Collector {
        final OwnerScope.Identity owner;final Preferences p;final Instant now;final LocalDate today;final ZoneId zone;
        final Map<String,Event> events=new HashMap<>();final List<String> unavailable=new ArrayList<>();boolean truncated;
        Collector(OwnerScope.Identity owner,Preferences p,Instant now){this.owner=owner;this.p=p;this.now=now;zone=ZoneId.of(p.timeZone());today=LocalDate.ofInstant(now,zone);}
        void category(String name,boolean enabled,Runnable source){
            if(!enabled)return;var before=new HashSet<>(events.keySet());
            try{source.run();}catch(RuntimeException e){events.keySet().retainAll(before);unavailable.add(name);}
        }
        void due(String cat,String kind,String source,String item,LocalDate date,int lead,boolean overdue,String title,String priority,String path,String recordId){
            if(date==null||date.isAfter(today.plusDays(lead))||date.isBefore(overdue?today.minusDays(7):today))return;
            String key=hash(owner.accountId()+"|"+cat+"|"+kind+"|"+source+"|"+item+"|"+date);
            String message=(date.isBefore(today)?"Recorded date passed: ":"Student-recorded date: ")+date;
            if(events.size()>=2000&&!events.containsKey(key)){truncated=true;return;}
            events.putIfAbsent(key,new Event(key,cat,kind,title,message,priority,date,null,path,recordId,date.plusDays(45)));
        }
        void completed(String cat,String kind,String source,Instant at,String title,String path){
            if(at==null||at.isAfter(now)||at.isBefore(now.minus(Duration.ofDays(14)))||!sourceId(source))return;
            LocalDate day=LocalDate.ofInstant(at,zone);String key=hash(owner.accountId()+"|"+cat+"|"+kind+"|"+source+"|"+at);
            if(events.size()>=2000&&!events.containsKey(key)){truncated=true;return;}
            events.putIfAbsent(key,new Event(key,cat,kind,title,"Recorded activity completed or saved in CareerOS.","LOW",null,at,path,null,day.plusDays(45)));
        }
        Observed finish(){var sorted=events.values().stream().sorted(Comparator.comparingInt((Event e)->switch(e.priority()){case "HIGH"->0;case "NORMAL"->1;default->2;}).thenComparing(e->e.due()==null?today:e.due()).thenComparing(Event::id)).toList();
            return new Observed(now,today,sorted, List.copyOf(unavailable),truncated);}
    }
    private static <T>List<T> list(List<T> values){return values==null?List.of():values;}
    private Observed observe(OwnerScope.Identity owner,Preferences p){
        var c=new Collector(owner,p,Instant.now());String email=owner.email();
        c.category("APPLICATIONS",p.applications(),()->{
            for(var a:applications.getApplications(email)){
                if(!sourceId(a.getId())||Boolean.TRUE.equals(a.getArchived())||a.getStatus()==null||INACTIVE.contains(a.getStatus()))continue;
                String id=a.getId();int lead=a.getReminderLeadDays()!=null&&a.getReminderLeadDays()>=0&&a.getReminderLeadDays()<=30?a.getReminderLeadDays():p.leadDays();
                if(ACTIVE_DEADLINE.contains(a.getStatus()))c.due("APPLICATIONS","APPLICATION_DEADLINE",id,"deadline",a.getDeadline(),lead,false,"Application deadline","HIGH","/application-tracker",id);
                for(var t:list(a.getTasks()))if(sourceId(t.id())&&!Boolean.TRUE.equals(t.completed()))c.due("APPLICATIONS","APPLICATION_TASK",id,t.id(),t.dueDate(),lead,true,"Application preparation task","NORMAL","/application-tracker",id);
                for(var r:list(a.getRounds()))if(sourceId(r.id())&&r.status()!=null&&ROUND_OPEN.contains(r.status()))c.due("APPLICATIONS",ASSESSMENT.contains(r.type())?"RECRUITMENT_ASSESSMENT":"INTERVIEW_ROUND",id,r.id(),r.date(),lead,false,ASSESSMENT.contains(r.type())?"Recruitment assessment":"Recorded recruitment round","HIGH","/application-tracker",id);
                for(var f:list(a.getCommunications()))if(sourceId(f.id())&&!Boolean.TRUE.equals(f.followUpDone()))c.due("APPLICATIONS","RECRUITER_FOLLOW_UP",id,f.id(),f.followUpDate(),lead,true,"Recorded follow-up reminder","NORMAL","/application-tracker",id);
                if(a.getOffer()!=null){if("OFFER".equals(a.getStatus()))c.due("APPLICATIONS","OFFER_DECISION",id,"offer",a.getOffer().decisionDeadline(),lead,false,"Offer decision deadline","HIGH","/application-tracker",id);
                    if(Set.of("OFFER","ACCEPTED","PRE_JOINING").contains(a.getStatus()))c.due("APPLICATIONS","JOINING_DATE",id,"joining",a.getOffer().joiningDate(),lead,false,"Recorded joining date","HIGH","/application-tracker",id);}
            }
        });
        c.category("GUIDED_PLANS",p.guidedPlans(),()->{for(var plan:guided.list(email))for(var task:plan.plan().tasks())
            if(sourceId(plan.id())&&sourceId(task.id())&&task.dueDate()!=null&&!"COMPLETED".equals(task.status())&&!"POSTPONED".equals(task.status()))c.due("GUIDED_PLANS","GUIDED_TASK",plan.id(),task.id(),LocalDate.parse(task.dueDate()),p.leadDays(),true,"Guided plan task","NORMAL","/copilot?tab=guidance",null);});
        c.category("CREDENTIALS",p.credentials(),()->{for(var r:credentials.get(email).entries())if(r.expiryDate()!=null)c.due("CREDENTIALS","CREDENTIAL_EXPIRY",r.id(),"expiry",LocalDate.parse(r.expiryDate()),p.leadDays(),false,"Recorded credential expiry","NORMAL","/profile",null);});
        c.category("INTERVIEW",p.interview(),()->{for(var s:interviews.list(email))if("COMPLETED".equals(s.status()))c.completed("INTERVIEW","INTERVIEW_COMPLETED",s.id(),s.completedAt(),"Saved interview practice completed","/interview-prep");});
        c.category("PROGRESS",p.progress(),()->{for(var s:progress.list(email))c.completed("PROGRESS","PROGRESS_SAVED",s.id(),Instant.parse(s.observation().observedAt()),"Career progress snapshot saved","/progress");});
        return c.finish();
    }
    private static long revision(NotificationStateRecord row){return row==null?0:row.getRevision();}
    private static Preferences prefs(NotificationStateRecord row){return row==null?defaults():row.getPreferences();}
    private static Map<String,Marker> state(NotificationStateRecord row){var out=new LinkedHashMap<String,Marker>();if(row!=null)for(var m:row.getMarkers())out.put(m.eventKey(),m);return out;}
    private static List<Event> visible(Observed obs,Map<String,Marker> state){return obs.events().stream().filter(e->!state.containsKey(e.id())||!state.get(e.id()).deleted()).toList();}
    private static View view(NotificationStateRecord row,Observed obs){
        var state=state(row);var all=visible(obs,state);var entries=all.stream().limit(MAX_VISIBLE).map(e->{var marker=state.get(e.id());return new Entry(e.id(),e.category(),e.kind(),e.title(),e.message(),e.priority(),e.due()==null?null:e.due().toString(),e.occurred()==null?null:e.occurred().toString(),e.path(),e.recordId(),marker!=null&&marker.read(),marker!=null&&marker.archived());}).toList();
        int unread=(int)entries.stream().filter(e->!e.read()&&!e.archived()).count();
        return new View(revision(row),obs.now().toString(),obs.today().toString(),prefs(row).timeZone(),prefs(row),entries,unread,obs.unavailable(),obs.truncated()||all.size()>MAX_VISIBLE);
    }
    public View get(String email){var owner=OwnerScope.require(email);privateWorkspace(owner);var row=load(owner);return view(row,observe(owner,prefs(row)));}
    public View update(String email,Mutation request){
        var owner=OwnerScope.require(email);privateWorkspace(owner);mutation(request);fresh(owner);var old=load(owner);if(revision(old)!=request.expectedRevision())throw conflict();
        Preferences p=request.action().equals("SET_PREFERENCES")?preferences(request.preferences()):prefs(old);
        var obs=observe(owner,p);var map=state(old);map.values().removeIf(m->LocalDate.parse(m.expiresOn()).isBefore(obs.today()));
        var visible=visible(obs,map).stream().limit(MAX_VISIBLE).toList();
        if(!request.action().equals("SET_PREFERENCES")){
            Set<String> selected=request.action().equals("READ_ALL")?new HashSet<>(visible.stream().filter(e->!map.containsKey(e.id())||!map.get(e.id()).archived()).map(Event::id).toList()):new HashSet<>(request.ids());
            if(!visible.stream().map(Event::id).collect(java.util.stream.Collectors.toSet()).containsAll(selected))throw conflict();
            for(var e:visible)if(selected.contains(e.id())){
                var prev=map.get(e.id());boolean read=prev!=null&&prev.read(),archived=prev!=null&&prev.archived(),deleted=false;
                switch(request.action()){case "READ","READ_ALL"->read=true;case "UNREAD"->read=false;case "ARCHIVE"->archived=true;case "RESTORE"->archived=false;case "DELETE"->deleted=true;default->throw invalid();}
                if(!read&&!archived&&!deleted)map.remove(e.id());else map.put(e.id(),new Marker(e.id(),read,archived,deleted,e.expires().toString()));
            }
        }
        if(map.size()>MAX_MARKERS)throw conflict();
        var next=markers(List.copyOf(map.values()));
        if(old!=null&&p.equals(old.getPreferences())&&next.equals(old.getMarkers()))return view(old,obs);
        if(revision(old)>=1_000_000_000L)throw conflict();long rev=revision(old)+1;
        NotificationStateRecord saved;
        if(old==null){try{saved=mongo.insert(NotificationStateRecord.builder().id(id(owner)).email(owner.email()).ownerAccountId(owner.accountId()).revision(rev).preferences(p).markers(next).build());}catch(DuplicateKeyException e){throw conflict();}}
        else saved=mongo.findAndModify(scope(owner).addCriteria(Criteria.where("revision").is(revision(old))),new Update().set("revision",rev).set("preferences",p).set("markers",next),FindAndModifyOptions.options().returnNew(true).upsert(false),NotificationStateRecord.class);
        if(saved==null)throw conflict();checked(owner,saved);if(saved.getRevision()!=rev||!saved.getPreferences().equals(p)||!saved.getMarkers().equals(next))throw unavailable();return view(saved,obs);
    }
}

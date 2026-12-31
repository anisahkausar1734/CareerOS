package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.GuidedPlanRecord;
import com.careeros.careeros_backend.model.GuidedPlanRecord.Saved;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static com.careeros.careeros_backend.service.GuidedPlanData.*;

/** Private saved local guidance. No provider, implicit generation or changes to
 * unrelated records. One account-incarnation document bounds cap atomically. */
@Service @RequiredArgsConstructor
public class GuidedPlanService {
    static final int MAX_PLANS=3;
    private static final long MAX_REVISION=1_000_000_000L;
    private final CentralAiPolicy policy;
    private final MongoTemplate mongo;
    private final UserRepository users;
    private final GuidedPlanContext context;
    public record View(String id,long revision,Plan plan,Instant createdAt,Instant updatedAt,String contextStatus){
        @Override public String toString(){return "Guided plan view[redacted]";}
    }
    private static ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Private career plan not found.");}
    private static ResponseStatusException conflict(){return new ResponseStatusException(HttpStatus.CONFLICT,"The saved career plan changed or its storage limit was reached. Refresh first.");}
    private void privateWorkspace(OwnerScope.Identity owner){if(!policy.privateWorkspaceRelease(owner.email()))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Private saved plans are only available in a reviewed private workspace.");}
    private void fresh(OwnerScope.Identity owner){if(users.findById(owner.accountId()).filter(owner::matches).isEmpty())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Verified account changed. Sign in again.");}
    private static void requireId(String id){if(!InterviewPracticeState.validUuid(id))throw invalid();}
    private static void requireRevision(Long value){if(value==null||value<1||value>MAX_REVISION)throw invalid();}
    private static String id(OwnerScope.Identity owner){return "guided-plans:"+owner.accountId();}
    private static Query scope(OwnerScope.Identity owner){return Query.query(Criteria.where("_id").is(id(owner)).and("email").is(owner.email()).and("ownerAccountId").is(owner.accountId()));}
    private static Query cas(OwnerScope.Identity owner,GuidedPlanRecord row){return scope(owner).addCriteria(Criteria.where("revision").is(row.getRevision()));}
    private static boolean validStamp(String s){return s==null||s.matches("[a-f0-9]{64}");}
    private static boolean validStored(Saved saved){
        try{return saved!=null&&InterviewPracticeState.validUuid(saved.id())&&saved.revision()>=1&&saved.revision()<=MAX_REVISION&&validStamp(saved.contextStamp())&&saved.createdAt()!=null&&saved.updatedAt()!=null&&!saved.updatedAt().isBefore(saved.createdAt())&&decode(saved.planJson())!=null;}
        catch(RuntimeException invalid){return false;}
    }
    private static GuidedPlanRecord checked(OwnerScope.Identity owner,GuidedPlanRecord row){
        if(row==null||!id(owner).equals(row.getId())||!owner.email().equals(row.getEmail())||!owner.accountId().equals(row.getOwnerAccountId())||row.getRevision()==null||row.getRevision()<1||row.getRevision()>MAX_REVISION||row.getPlans()==null||row.getPlans().size()>MAX_PLANS||row.getPlans().stream().anyMatch(x->!validStored(x))||row.getPlans().stream().map(Saved::id).distinct().count()!=row.getPlans().size())throw unavailable();
        return row;
    }
    private GuidedPlanRecord load(OwnerScope.Identity owner){var row=mongo.findOne(scope(owner),GuidedPlanRecord.class);return row==null?null:checked(owner,row);}
    private static Saved find(GuidedPlanRecord row,String id){if(row==null)throw missing();return row.getPlans().stream().filter(x->id.equals(x.id())).findFirst().orElseThrow(GuidedPlanService::missing);}
    private static View view(Saved row,String current){
        String status=row.contextStamp()==null||current==null?"UNKNOWN":row.contextStamp().equals(current)?"CURRENT":"STALE";
        return new View(row.id(),row.revision(),decode(row.planJson()),row.createdAt(),row.updatedAt(),status);
    }
    private static Instant now(){return Instant.now().truncatedTo(ChronoUnit.MILLIS);}
    private void replace(OwnerScope.Identity owner,GuidedPlanRecord row,List<Saved> plans){
        if(row.getRevision()>=MAX_REVISION)throw conflict();
        var updated=mongo.findAndModify(cas(owner,row),new Update().set("plans",List.copyOf(plans)).set("revision",row.getRevision()+1),FindAndModifyOptions.options().returnNew(true).upsert(false),GuidedPlanRecord.class);
        if(updated==null)throw conflict();checked(owner,updated);
        if(updated.getRevision()!=row.getRevision()+1||!updated.getPlans().equals(plans))throw unavailable();
    }
    record ProgressCounts(int plans,int tasks,int completed){}
    ProgressCounts progressCounts(OwnerScope.Identity owner){
        privateWorkspace(owner);var row=load(owner);if(row==null)return new ProgressCounts(0,0,0);
        int tasks=0,completed=0;
        for(var saved:row.getPlans()){var plan=decode(saved.planJson());tasks+=plan.tasks().size();completed+=(int)plan.tasks().stream().filter(t->"COMPLETED".equals(t.status())).count();}
        return new ProgressCounts(row.getPlans().size(),tasks,completed);
    }
    public List<View> list(String email){
        var owner=OwnerScope.require(email);privateWorkspace(owner);var row=load(owner);if(row==null||row.getPlans().isEmpty())return List.of();
        String current=context.current(owner);return row.getPlans().stream().map(x->view(x,current)).sorted(Comparator.comparing(View::updatedAt).reversed()).toList();
    }
    public View create(String email,CreateRequest request){
        var owner=OwnerScope.require(email);privateWorkspace(owner);if(request==null)throw invalid();requireId(request.operationId());String payload=encode(request.plan());fresh(owner);
        var row=load(owner);String current=context.current(owner);
        if(row!=null){
            var old=row.getPlans().stream().filter(x->request.operationId().equals(x.id())).findFirst();
            if(old.isPresent()){if(old.get().revision()!=1||!payload.equals(old.get().planJson()))throw conflict();return view(old.get(),current);}
            if(row.getPlans().size()>=MAX_PLANS)throw conflict();
        }
        Instant now=now();var saved=new Saved(request.operationId(),1,payload,current,now,now);
        if(row==null){
            var created=GuidedPlanRecord.builder().id(id(owner)).email(owner.email()).ownerAccountId(owner.accountId()).revision(1L).plans(List.of(saved)).build();
            try{var inserted=checked(owner,mongo.insert(created));if(!inserted.getPlans().equals(List.of(saved)))throw unavailable();return view(saved,current);}
            catch(DuplicateKeyException concurrent){throw conflict();}
        }
        var next=new ArrayList<>(row.getPlans());next.add(saved);replace(owner,row,next);return view(saved,current);
    }
    public View edit(String email,String id,EditRequest request){
        var owner=OwnerScope.require(email);privateWorkspace(owner);requireId(id);if(request==null||request.refreshContext()==null)throw invalid();requireRevision(request.expectedRevision());
        String payload=encode(request.plan());fresh(owner);var row=load(owner);var old=find(row,id);
        if(old.revision()!=request.expectedRevision()||old.revision()>=MAX_REVISION)throw conflict();
        String current=context.current(owner),stamp=request.refreshContext()?current:old.contextStamp();
        if(payload.equals(old.planJson())&&Objects.equals(stamp,old.contextStamp()))return view(old,current);
        var saved=new Saved(id,old.revision()+1,payload,stamp,old.createdAt(),now());var next=new ArrayList<>(row.getPlans());next.set(next.indexOf(old),saved);replace(owner,row,next);return view(saved,current);
    }
    public void delete(String email,String id,Long expectedRevision){
        var owner=OwnerScope.require(email);privateWorkspace(owner);requireId(id);requireRevision(expectedRevision);fresh(owner);
        var row=load(owner);var old=find(row,id);if(old.revision()!=expectedRevision)throw conflict();var next=new ArrayList<>(row.getPlans());next.remove(old);replace(owner,row,next);
    }
    /** Export only validated owner-private data; never expose stamp or raw storage JSON. */
    static List<Map<String,Object>> exportPlans(Object raw){
        if(!(raw instanceof List<?> rows)||rows.size()>MAX_PLANS)throw unavailable();List<Map<String,Object>> result=new ArrayList<>();Set<String> ids=new HashSet<>();
        for(Object value:rows){
            if(!(value instanceof Map<?,?> m)||!((m.containsKey("id")?m.get("id"):m.get("_id")) instanceof String id)||!InterviewPracticeState.validUuid(id)||!ids.add(id)||!(m.get("revision") instanceof Integer||m.get("revision") instanceof Long)||!(m.get("planJson") instanceof String json)||!(m.get("createdAt") instanceof Date created)||!(m.get("updatedAt") instanceof Date updated))throw unavailable();
            long revision=((Number)m.get("revision")).longValue();if(revision<1||revision>MAX_REVISION||updated.before(created))throw unavailable();
            result.add(Map.of("id",id,"revision",revision,"plan",decode(json),"createdAt",created,"updatedAt",updated));
        }
        return List.copyOf(result);
    }
}

package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.CareerProgressSnapshotRecord;
import com.careeros.careeros_backend.model.CareerProgressSnapshotRecord.Saved;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import static com.careeros.careeros_backend.service.CareerProgressMetrics.*;

/** Explicit current observations and immutable saved history, no automatic
 * snapshot creation or reconstruction of earlier achievement dates. */
@Service @RequiredArgsConstructor
public class LocalProgressObservationService {
    static final int MAX_SNAPSHOTS=12;
    private static final long MAX_REVISION=1_000_000_000L;
    private final CentralAiPolicy policy;
    private final CareerProgressMetrics metrics;
    private final MongoTemplate mongo;
    private final UserRepository users;
    public record CreateRequest(String operationId,String purpose){}
    public record View(String id,long revision,Observation observation){}
    private static ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Private progress observation not found.");}
    private static ResponseStatusException conflict(){return new ResponseStatusException(HttpStatus.CONFLICT,"Progress observation changed or the private limit was reached. Refresh or delete an old observation first.");}
    private void privateWorkspace(OwnerScope.Identity owner){if(!policy.privateWorkspaceRelease(owner.email()))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Private progress snapshots are only available in a reviewed private workspace.");}
    private void fresh(OwnerScope.Identity owner){if(users.findById(owner.accountId()).filter(owner::matches).isEmpty())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Verified account changed. Sign in again.");}
    private static void requireId(String id){if(!InterviewPracticeState.validUuid(id))throw invalid();}
    private static String id(OwnerScope.Identity owner){return "progress-snapshots:"+owner.accountId();}
    private static Query scope(OwnerScope.Identity owner){return Query.query(Criteria.where("_id").is(id(owner)).and("email").is(owner.email()).and("ownerAccountId").is(owner.accountId()));}
    private static Query cas(OwnerScope.Identity owner,CareerProgressSnapshotRecord row){return scope(owner).addCriteria(Criteria.where("revision").is(row.getRevision()));}
    private static boolean valid(Saved row){
        try{return row!=null&&InterviewPracticeState.validUuid(row.id())&&InterviewPracticeState.validUuid(row.operationId())&&!row.id().equals(row.operationId())&&row.revision()==1&&decode(row.observationJson())!=null;}
        catch(RuntimeException malformed){return false;}
    }
    private static CareerProgressSnapshotRecord checked(OwnerScope.Identity owner,CareerProgressSnapshotRecord row){
        if(row==null||!id(owner).equals(row.getId())||!owner.email().equals(row.getEmail())||!owner.accountId().equals(row.getOwnerAccountId())||row.getRevision()==null||row.getRevision()<1||row.getRevision()>MAX_REVISION||row.getSnapshots()==null||row.getSnapshots().size()>MAX_SNAPSHOTS||row.getSnapshots().stream().anyMatch(x->!valid(x))||row.getSnapshots().stream().map(Saved::id).distinct().count()!=row.getSnapshots().size()||row.getSnapshots().stream().map(Saved::operationId).distinct().count()!=row.getSnapshots().size())throw inconsistent();
        return row;
    }
    private CareerProgressSnapshotRecord load(OwnerScope.Identity owner){var row=mongo.findOne(scope(owner),CareerProgressSnapshotRecord.class);return row==null?null:checked(owner,row);}
    private static View view(Saved row){return new View(row.id(),row.revision(),decode(row.observationJson()));}
    private void replace(OwnerScope.Identity owner,CareerProgressSnapshotRecord row,List<Saved> snapshots){
        if(row.getRevision()>=MAX_REVISION)throw conflict();
        var updated=mongo.findAndModify(cas(owner,row),new Update().set("snapshots",List.copyOf(snapshots)).set("revision",row.getRevision()+1),FindAndModifyOptions.options().returnNew(true).upsert(false),CareerProgressSnapshotRecord.class);
        if(updated==null)throw conflict();checked(owner,updated);if(updated.getRevision()!=row.getRevision()+1||!updated.getSnapshots().equals(snapshots))throw inconsistent();
    }
    public Observation current(String email,String purpose){var owner=OwnerScope.require(email);privateWorkspace(owner);return metrics.current(owner,purpose);}
    public List<View> list(String email){
        var owner=OwnerScope.require(email);privateWorkspace(owner);var row=load(owner);
        return row==null?List.of():row.getSnapshots().stream().map(LocalProgressObservationService::view).sorted(Comparator.comparing((View v)->java.time.Instant.parse(v.observation().observedAt())).reversed()).toList();
    }
    public View create(String email,CreateRequest input){
        var owner=OwnerScope.require(email);privateWorkspace(owner);if(input==null)throw invalid();requireId(input.operationId());String purpose=purpose(input.purpose());fresh(owner);
        var row=load(owner);
        if(row!=null){
            var previous=row.getSnapshots().stream().filter(x->x.operationId().equals(input.operationId())).findFirst();
            if(previous.isPresent()){var v=view(previous.get());if(!purpose.equals(v.observation().context().purpose()))throw conflict();return v;}
            if(row.getSnapshots().size()>=MAX_SNAPSHOTS)throw conflict();
        }
        Observation observation=metrics.current(owner,purpose);
        if(observation.metrics().values().stream().allMatch(Objects::isNull))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"No progress source could be observed. Refresh available records before saving.");
        Set<String> used=new HashSet<>();used.add(input.operationId());if(row!=null)row.getSnapshots().forEach(x->used.add(x.id()));
        String snapshotId;do{snapshotId=UUID.randomUUID().toString();}while(used.contains(snapshotId));
        var saved=new Saved(snapshotId,input.operationId(),1,encode(observation));fresh(owner);
        if(row==null){
            var created=CareerProgressSnapshotRecord.builder().id(id(owner)).email(owner.email()).ownerAccountId(owner.accountId()).revision(1L).snapshots(List.of(saved)).build();
            try{var inserted=checked(owner,mongo.insert(created));if(!inserted.getSnapshots().equals(List.of(saved)))throw inconsistent();return view(saved);}
            catch(DuplicateKeyException concurrent){throw conflict();}
        }
        var next=new ArrayList<>(row.getSnapshots());next.add(saved);replace(owner,row,next);return view(saved);
    }
    public void delete(String email,String id,Long expectedRevision){
        var owner=OwnerScope.require(email);privateWorkspace(owner);requireId(id);if(expectedRevision==null||expectedRevision<1||expectedRevision>MAX_REVISION)throw invalid();fresh(owner);
        var row=load(owner);if(row==null)throw missing();var old=row.getSnapshots().stream().filter(x->id.equals(x.id())).findFirst().orElseThrow(LocalProgressObservationService::missing);
        if(old.revision()!=expectedRevision)throw conflict();var next=new ArrayList<>(row.getSnapshots());next.remove(old);replace(owner,row,next);
    }
    public static void validateRequest(JsonNode root){
        if(root==null||!root.isObject()||!new HashSet<>(root.propertyNames()).equals(Set.of("operationId","purpose"))||!root.get("operationId").isTextual()||!root.get("purpose").isTextual())throw invalid();
    }
    static List<Map<String,Object>> exportSnapshots(Object raw){
        if(!(raw instanceof List<?> rows)||rows.size()>MAX_SNAPSHOTS)throw inconsistent();List<Map<String,Object>> result=new ArrayList<>();Set<String> ids=new HashSet<>();
        for(Object row:rows){
            if(!(row instanceof Map<?,?> m)||!((m.containsKey("id")?m.get("id"):m.get("_id")) instanceof String id)||!InterviewPracticeState.validUuid(id)||!ids.add(id)||!(m.get("revision") instanceof Integer||m.get("revision") instanceof Long)||((Number)m.get("revision")).longValue()!=1||!(m.get("observationJson") instanceof String json))throw inconsistent();
            var decoded=decode(json);result.add(Map.of("id",id,"revision",1L,"observation",decoded));
        }
        return List.copyOf(result);
    }
}

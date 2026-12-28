package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import java.time.Instant;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import static com.careeros.careeros_backend.service.AiCopilotProtocol.*;

/** Owner-local conversation organization. Fixed single-document CAS bounds
 * account storage; references never duplicate private answers. */
@Service @RequiredArgsConstructor
public class AiThreadService {
    static final int MAX_THREADS=5,MAX_RESULTS=4;
    static final long MAX_REVISION=1_000_000_000L;
    private final CentralAiPolicy policy;
    private final MongoTemplate mongo;
    private final UserRepository users;
    public record Ref(String resultId,Long revision){}
    public record CreateRequest(String operationId,String name,List<Ref> results){@Override public String toString(){return "AI thread create[redacted]";}}
    public record EditRequest(Long expectedRevision,String name,List<Ref> results){@Override public String toString(){return "AI thread edit[redacted]";}}
    public record View(String id,long revision,String name,List<Ref> results,Instant createdAt,Instant updatedAt){
        @Override public String toString(){return "AI thread[redacted]";}
    }
    private static ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Private conversation not found.");}
    private static ResponseStatusException conflict(){return new ResponseStatusException(HttpStatus.CONFLICT,"Conversation changed, contains an unavailable result, or reached its limit. Refresh and edit it first.");}
    private static String id(OwnerScope.Identity owner){return "ai-conversations:"+owner.accountId();}
    private static Query scope(OwnerScope.Identity owner){return Query.query(Criteria.where("_id").is(id(owner)).and("email").is(owner.email()).and("ownerAccountId").is(owner.accountId()));}
    private static Query cas(OwnerScope.Identity owner,AiThreadRecord row){return scope(owner).addCriteria(Criteria.where("revision").is(row.getRevision()));}
    private void localOnly(){if(policy.hosted()||!policy.localRelease())throw CentralAiQuota.unavailable();}
    private void fresh(OwnerScope.Identity owner){if(users.findById(owner.accountId()).filter(owner::matches).isEmpty())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Verified account changed. Sign in again.");}
    private static void requireId(String value){if(!InterviewPracticeState.validUuid(value))throw invalid();}
    private static void requireRevision(Long r){if(r==null||r<1||r>MAX_REVISION)throw invalid();}
    static String name(String raw){
        String value=safeQuestion(raw,80);
        if(value.codePoints().anyMatch(Character::isISOControl))throw invalid();
        return value;
    }
    static List<Ref> refs(List<Ref> refs){
        if(refs==null||refs.size()>MAX_RESULTS)throw invalid();Set<String> ids=new HashSet<>();
        for(Ref ref:refs){if(ref==null)throw invalid();requireId(ref.resultId());requireRevision(ref.revision());if(!ids.add(ref.resultId()))throw invalid();}
        return List.copyOf(refs);
    }
    private static boolean validView(View v){
        try{return v!=null&&InterviewPracticeState.validUuid(v.id())&&v.revision()>=1&&v.revision()<=MAX_REVISION&&name(v.name()).equals(v.name())&&refs(v.results()).equals(v.results())&&v.createdAt()!=null&&v.updatedAt()!=null&&!v.updatedAt().isBefore(v.createdAt());}
        catch(RuntimeException malformed){return false;}
    }
    private static AiThreadRecord checked(OwnerScope.Identity owner,AiThreadRecord row){
        if(row==null||!id(owner).equals(row.getId())||!owner.email().equals(row.getEmail())||!owner.accountId().equals(row.getOwnerAccountId())||row.getRevision()==null||row.getRevision()<1||row.getRevision()>MAX_REVISION||row.getThreads()==null||row.getThreads().size()>MAX_THREADS||row.getThreads().stream().anyMatch(v->!validView(v))||row.getThreads().stream().map(View::id).distinct().count()!=row.getThreads().size())throw CentralAiQuota.unavailable();
        return row;
    }
    private AiThreadRecord load(OwnerScope.Identity owner){var row=mongo.findOne(scope(owner),AiThreadRecord.class);return row==null?null:checked(owner,row);}
    private static View find(AiThreadRecord row,String id){if(row==null)throw missing();return row.getThreads().stream().filter(t->id.equals(t.id())).findFirst().orElseThrow(AiThreadService::missing);}
    private AiCopilotRecord result(OwnerScope.Identity owner,Ref ref){
        var row=mongo.findOne(Query.query(Criteria.where("email").is(owner.email()).and("ownerAccountId").is(owner.accountId()).and("resultId").is(ref.resultId())),AiCopilotRecord.class);
        if(row==null||!CentralAiService.valid(owner,row)||!ref.resultId().equals(row.getResultId())||Boolean.TRUE.equals(row.getHidden())||!"SUCCEEDED".equals(row.getStatus())||!ref.revision().equals(row.getRevision())||row.getAnswer()==null||row.getGeneratedAt()==null)throw conflict();
        return row;
    }
    private void validateResults(OwnerScope.Identity owner,List<Ref> refs){for(Ref ref:refs)result(owner,ref);}
    public List<View> list(String email){
        var owner=OwnerScope.require(email);localOnly();var row=load(owner);return row==null?List.of():List.copyOf(row.getThreads());
    }
    private void replace(OwnerScope.Identity owner,AiThreadRecord row,List<View> threads){
        if(row.getRevision()>=MAX_REVISION)throw conflict();
        var updated=mongo.findAndModify(cas(owner,row),new Update().set("threads",List.copyOf(threads)).set("revision",row.getRevision()+1),FindAndModifyOptions.options().returnNew(true).upsert(false),AiThreadRecord.class);
        if(updated==null)throw conflict();
        checked(owner,updated);if(updated.getRevision()!=row.getRevision()+1||!updated.getThreads().equals(threads))throw CentralAiQuota.unavailable();
    }
    public View create(String email,CreateRequest request){
        var owner=OwnerScope.require(email);localOnly();if(request==null)throw invalid();requireId(request.operationId());
        String name=name(request.name());var refs=refs(request.results());fresh(owner);
        var row=load(owner);
        if(row!=null){
            var existing=row.getThreads().stream().filter(v->request.operationId().equals(v.id())).findFirst();
            if(existing.isPresent()){
                var v=existing.get();if(v.revision()!=1||!name.equals(v.name())||!refs.equals(v.results()))throw conflict();return v;
            }
        }
        validateResults(owner,refs);Instant now=Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS);var view=new View(request.operationId(),1,name,refs,now,now);
        if(row==null){
            var created=AiThreadRecord.builder().id(id(owner)).email(owner.email()).ownerAccountId(owner.accountId()).revision(1L).threads(List.of(view)).build();
            try{var inserted=checked(owner,mongo.insert(created));if(!inserted.getThreads().equals(List.of(view)))throw CentralAiQuota.unavailable();return view;}
            catch(DuplicateKeyException concurrent){throw conflict();}
        }
        if(row.getThreads().size()>=MAX_THREADS)throw conflict();
        var next=new ArrayList<>(row.getThreads());next.add(view);replace(owner,row,next);return view;
    }
    public View edit(String email,String id,EditRequest request){
        var owner=OwnerScope.require(email);localOnly();requireId(id);if(request==null)throw invalid();requireRevision(request.expectedRevision());
        String name=name(request.name());var refs=refs(request.results());fresh(owner);var row=load(owner);var old=find(row,id);
        if(old.revision()!=request.expectedRevision()||old.revision()>=MAX_REVISION)throw conflict();
        validateResults(owner,refs);
        if(old.name().equals(name)&&old.results().equals(refs))return old;
        var updated=new View(id,old.revision()+1,name,refs,old.createdAt(),Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS));var next=new ArrayList<>(row.getThreads());next.set(next.indexOf(old),updated);replace(owner,row,next);return updated;
    }
    public void delete(String email,String id,Long expectedRevision){
        var owner=OwnerScope.require(email);localOnly();requireId(id);requireRevision(expectedRevision);fresh(owner);
        var row=load(owner);var old=find(row,id);if(old.revision()!=expectedRevision)throw conflict();
        var next=new ArrayList<>(row.getThreads());next.remove(old);replace(owner,row,next);
        // Empty account document remains (bounded, no private thread data).
        // Underlying independent result records are never deleted here.
    }
    Map<String,Object> context(OwnerScope.Identity owner,String threadId,long revision,String summary){
        localOnly();var state=load(owner);var view=find(state,threadId);if(view.revision()!=revision||view.results().isEmpty())throw conflict();
        List<Map<String,Object>> excerpts=new ArrayList<>();
        List<Map<String,Object>> binding=new ArrayList<>();
        for(Ref ref:view.results()){
            var row=result(owner,ref);String answer=validateStored(row.getAnswer()).answer();int end=Math.min(250,answer.length());
            if(end<answer.length()&&end>0&&Character.isHighSurrogate(answer.charAt(end-1)))end--;
            excerpts.add(Map.of("historicalAiAnswerExcerpt",answer.substring(0,end),"excerptTruncated",end<answer.length(),"historicalFeature",CentralAiService.feature(row)));
            binding.add(Map.of("resultId",ref.resultId(),"revision",ref.revision()));
        }
        return Map.of("orderedHistoricalAnswers",excerpts,"studentConfirmedSummary",summary,"_localThreadRefs",Map.of("collectionRevision",state.getRevision(),"orderedRefs",binding));
    }
    public static void validateRequest(JsonNode node,boolean create){
        Set<String> fields=Set.of(create?"operationId":"expectedRevision","name","results");
        if(node==null||!node.isObject()||!new HashSet<>(node.propertyNames()).equals(fields)||!node.get("name").isTextual())throw invalid();
        JsonNode key=node.get(create?"operationId":"expectedRevision"),rows=node.get("results");
        if(create?!key.isTextual():!key.isIntegralNumber()||!key.canConvertToLong())throw invalid();
        if(!rows.isArray()||rows.size()>MAX_RESULTS)throw invalid();
        for(JsonNode ref:rows)if(!ref.isObject()||!new HashSet<>(ref.propertyNames()).equals(Set.of("resultId","revision"))||!ref.get("resultId").isTextual()||!ref.get("revision").isIntegralNumber()||!ref.get("revision").canConvertToLong())throw invalid();
    }
    /** All nested fields are explicitly projected; never return raw documents. */
    static List<Map<String,Object>> exportThreads(Object raw){
        if(!(raw instanceof List<?> rows)||rows.size()>MAX_THREADS)throw conflict();
        List<Map<String,Object>> out=new ArrayList<>();
        for(Object item:rows){
            if(!(item instanceof Map<?,?> m)||!((m.containsKey("id")?m.get("id"):m.get("_id")) instanceof String id)||!(m.get("revision") instanceof Number rev)||!(m.get("name") instanceof String n)||!(m.get("results") instanceof List<?> references)||!(m.get("createdAt") instanceof Date created)||!(m.get("updatedAt") instanceof Date updated))throw conflict();
            List<Ref> refs=new ArrayList<>();
            for(Object entry:references){if(!(entry instanceof Map<?,?> r)||!(r.get("resultId") instanceof String rid)||!(r.get("revision") instanceof Number rr))throw conflict();refs.add(new Ref(rid,rr.longValue()));}
            var view=new View(id,rev.longValue(),n,refs,created.toInstant(),updated.toInstant());if(!validView(view))throw conflict();
            out.add(Map.of("id",id,"revision",rev.longValue(),"name",n,"results",List.copyOf(refs),"createdAt",created,"updatedAt",updated));
        }
        return List.copyOf(out);
    }
}

package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.AiCopilotRecord;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import java.time.*;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.*;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import lombok.RequiredArgsConstructor;
import static com.careeros.careeros_backend.service.AiCopilotProtocol.*;

/** Central orchestration: exact-owner fingerprint, explicit consent preview,
 * atomic lease and quota before one provider invocation; no background send. */
@Service @RequiredArgsConstructor
public class CentralAiService {
    static final int MAX_RESULTS=10;
    private static final long MAX_REVISION=1_000_000_000L;
    private static final Set<String> STATUSES=Set.of("SUCCEEDED","IN_PROGRESS","FAILED","UNKNOWN");
    private static final Object[] LOCKS=new Object[64];
    static{Arrays.setAll(LOCKS,i->new Object());}
    private final CentralAiPolicy policy;
    private final MongoTemplate mongo;
    private final StudentProfileRepository profiles;
    private final UserRepository users;
    private final CentralAiQuota quota;
    private final CentralAiIntegrity integrity;
    private final CentralAiProvider provider;
    private final AiFeatureContext featureContext;
    private final AiThreadService threads;
    private final byte[] previewSecret=new java.security.SecureRandom().generateSeed(32);
    public record Status(boolean enabled,String provider,String model,String message,int retainedLimit){}
    public record Preview(String operationId,String question,String language,boolean includeProfile,boolean regenerate,String systemInstruction,String userPayload,
        String previewToken,Instant expiresAt,String provider,String model,boolean cached,String feature,boolean includeFeatureContext,String referenceId,Long referenceRevision,String priorResultId,Long priorRevision,String priorSummary,String referenceVersion,String threadId,Long threadRevision,String threadSummary){@Override public String toString(){return "AI preview[redacted]";}}
    public record View(String id,long revision,String status,String provider,String model,Instant generatedAt,Instant updatedAt,Answer answer,boolean cacheHit,String message,String feature,String promptVersion){
        @Override public String toString(){return "AI result[redacted]";}
    }
    private record Lease(AiCopilotRecord row,boolean acquired,boolean cacheHit){}
    public Status status(){
        var c=policy.current();
        if(c.isPresent())try{integrity.require();}catch(RuntimeException unavailable){c=Optional.empty();}
        return new Status(c.isPresent(),CentralAiPolicy.PROVIDER,c.map(CentralAiPolicy.Configuration::model).orElse(null),
            c.isPresent()?"External AI requires explicit adult consent for each exact preview.":"External AI is disabled or the free/privacy verification is unavailable. Local guidance remains available.",MAX_RESULTS);
    }
    private CentralAiPolicy.Configuration config(){return policy.current().orElseThrow(CentralAiQuota::unavailable);}
    private void localOnly(){if(policy.hosted()||!policy.localRelease())throw CentralAiQuota.unavailable();}
    private void reviewRelease(OwnerScope.Identity owner){if(policy.hosted()){if(policy.fullInviteConfigured()){if(owner.legacyUnboundAllowed()||!policy.fullInviteFor(owner.email())||!policy.fullInviteOwner(fresh(owner)))throw CentralAiQuota.unavailable();}else if(!policy.hostedValidationFor(owner.email()))throw CentralAiQuota.unavailable();}else localOnly();}
    private void dispatchRelease(OwnerScope.Identity owner){reviewRelease(owner);if(policy.fullInviteConfigured()&&!policy.fullGroqFor(owner.email()))throw CentralAiQuota.unavailable();}
    private void hostedFixture(Input input){
        if(!policy.hosted())return;
        if(policy.fullInviteConfigured()){
            if(input.includeProfile()||input.regenerate()||input.feature()!=Feature.COPILOT||input.includeFeatureContext()||input.referenceId()!=null||input.referenceRevision()!=null||input.referenceVersion()!=null||input.priorResultId()!=null||input.priorRevision()!=null||input.priorSummary()!=null||input.threadId()!=null||input.threadRevision()!=null||input.threadSummary()!=null)throw CentralAiQuota.unavailable();
            return;
        }
        if(!com.careeros.careeros_backend.config.HostedValidationPolicy.QUESTION.equals(input.question())||!"ENGLISH".equals(input.language())||input.includeProfile()||input.regenerate()||input.feature()!=Feature.COPILOT||input.includeFeatureContext()||
            input.referenceId()!=null||input.referenceRevision()!=null||input.referenceVersion()!=null||input.priorResultId()!=null||input.priorRevision()!=null||input.priorSummary()!=null||input.threadId()!=null||input.threadRevision()!=null||input.threadSummary()!=null)
            throw CentralAiQuota.unavailable();
    }
    private com.careeros.careeros_backend.model.User fresh(OwnerScope.Identity owner){return users.findById(owner.accountId()).filter(owner::matches).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Verified account changed. Sign in again."));}
    private Prompt build(OwnerScope.Identity owner,CentralAiPolicy.Configuration c,Input input){
        dispatchRelease(owner);hostedFixture(input);
        var profile=input.includeProfile()?OwnedStudentRecords.profile(profiles,owner.email()).orElse(null):null;
        Map<String,Object> context=input.includeFeatureContext()?featureContext.build(owner,input):Map.of();
        Map<String,Object> prior=Map.of();
        if(input.priorResultId()!=null){
            var row=mongo.findOne(byResult(owner,input.priorResultId()),AiCopilotRecord.class);
            if(row==null||!valid(owner,row)||!input.priorResultId().equals(row.getResultId())||Boolean.TRUE.equals(row.getHidden()))
                throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Selected private AI result not found.");
            if(!input.priorRevision().equals(row.getRevision())||"IN_PROGRESS".equals(row.getStatus())||row.getAnswer()==null||row.getGeneratedAt()==null)throw AiFeatureContext.changed();
            String answer=validateStored(row.getAnswer()).answer();int end=Math.min(answer.length(),400);
            if(end<answer.length()&&end>0&&Character.isHighSurrogate(answer.charAt(end-1)))end--;
            prior=Map.of("historicalAiAnswerExcerpt",answer.substring(0,end),"excerptTruncated",end<answer.length(),"historicalFeature",feature(row),
                "studentConfirmedSummary",input.priorSummary());
        }
        if(input.threadId()!=null)prior=threads.context(owner,input.threadId(),input.threadRevision(),input.threadSummary());
        return prompt(owner.accountId(),c.model(),input,profile,context,prior);
    }
    static String feature(AiCopilotRecord row){return row.getFeature()==null?Feature.COPILOT.name():row.getFeature();}
    private static boolean validVersion(AiCopilotRecord row){
        if(VERSION.equals(row.getPromptVersion()))return Feature.COPILOT.name().equals(feature(row));
        if(row.getFeature()==null)return false;
        try{Feature feature=Feature.valueOf(row.getFeature());return VERSION_V4.equals(row.getPromptVersion())||(V3_FEATURES.contains(feature)?VERSION_V3.equals(row.getPromptVersion()):VERSION_V2.equals(row.getPromptVersion()));}catch(RuntimeException bad){return false;}
    }
    private static Object lock(OwnerScope.Identity owner){return LOCKS[Math.floorMod(owner.accountId().hashCode(),LOCKS.length)];}
    private static String slot(OwnerScope.Identity owner,int index){return "ai-copilot:"+owner.accountId()+":"+index;}
    private static Criteria scope(OwnerScope.Identity owner){return Criteria.where("email").is(owner.email()).and("ownerAccountId").is(owner.accountId());}
    private static Query fingerprint(OwnerScope.Identity owner,String value){return Query.query(scope(owner).and("fingerprint").is(value));}
    private static Query byResult(OwnerScope.Identity owner,String value){return Query.query(scope(owner).and("resultId").is(value));}
    private static Query cas(OwnerScope.Identity owner,AiCopilotRecord row){
        return Query.query(scope(owner).and("_id").is(row.getId()).and("resultId").is(row.getResultId()).and("revision").is(row.getRevision()).and("status").is(row.getStatus()));
    }
    static boolean valid(OwnerScope.Identity owner,AiCopilotRecord row){
        if(row==null||!owner.email().equals(row.getEmail())||!owner.accountId().equals(row.getOwnerAccountId())||!InterviewPracticeState.validUuid(row.getResultId())||
            row.getRevision()==null||row.getRevision()<1||row.getRevision()>MAX_REVISION||row.getStatus()==null||!STATUSES.contains(row.getStatus())||
            row.getFingerprint()==null||!row.getFingerprint().matches("[a-f0-9]{64}")||row.getOperations()==null||row.getOperations().isEmpty()||row.getOperations().size()>20||
            row.getOperations().stream().anyMatch(id->!InterviewPracticeState.validUuid(id))||new HashSet<>(row.getOperations()).size()!=row.getOperations().size()||
            !CentralAiPolicy.MODEL.equals(row.getModel())||!validVersion(row)||row.getLanguage()==null||!LANGUAGES.contains(row.getLanguage())||
            row.getCreatedAt()==null||row.getUpdatedAt()==null||row.getLastAttemptAt()==null||row.getHidden()==null||
            Boolean.TRUE.equals(row.getHidden())&&(!"UNKNOWN".equals(row.getStatus())||row.getAnswer()!=null))return false;
        if(row.getAnswer()!=null){validateStored(row.getAnswer());if(row.getGeneratedAt()==null)return false;}
        else if("SUCCEEDED".equals(row.getStatus())||row.getGeneratedAt()!=null)return false;
        for(int n=1;n<=MAX_RESULTS;n++)if(slot(owner,n).equals(row.getId()))return true;
        return false;
    }
    private static AiCopilotRecord checked(OwnerScope.Identity owner,AiCopilotRecord row){if(!valid(owner,row))throw CentralAiQuota.unavailable();return row;}
    private AiCopilotRecord find(OwnerScope.Identity owner,String fp){
        var row=mongo.findOne(fingerprint(owner,fp),AiCopilotRecord.class);
        if(row!=null&&(!valid(owner,row)||!fp.equals(row.getFingerprint())))throw CentralAiQuota.unavailable();return row;
    }
    private static String displayed(AiCopilotRecord row){
        return "IN_PROGRESS".equals(row.getStatus())&&!row.getLastAttemptAt().plusSeconds(35).isAfter(Instant.now())?"UNKNOWN":row.getStatus();
    }
    private static View view(AiCopilotRecord row,boolean hit){
        String status=displayed(row);
        String message=switch(status){
            case "SUCCEEDED"->hit?"Saved AI result reused without an external request.":"AI-generated guidance; verify important recommendations.";
            case "IN_PROGRESS"->"An identical request is already being processed.";
            case "UNKNOWN"->"The outcome could not be confirmed. This identical request will not be sent again automatically.";
            default->"AI generation was unavailable. Any previous successful result remains saved.";
        };
        return new View(row.getResultId(),row.getRevision(),status,CentralAiPolicy.PROVIDER,row.getModel(),row.getGeneratedAt(),row.getUpdatedAt(),row.getAnswer(),hit,message,feature(row),row.getPromptVersion());
    }
    public Preview preview(String email,PreviewRequest request){
        var owner=OwnerScope.require(email);dispatchRelease(owner);var c=config();integrity.require();var p=build(owner,c,input(request));
        var previous=find(owner,p.fingerprint());Instant expiry=Instant.now().plusSeconds(300);
        return new Preview(p.input().operationId(),p.input().question(),p.input().language(),p.input().includeProfile(),p.input().regenerate(),p.systemInstruction(),p.userPayload(),
            token(previewSecret,p,expiry),expiry,CentralAiPolicy.PROVIDER,c.model(),previous!=null&&!Boolean.TRUE.equals(previous.getHidden())&&previous.getAnswer()!=null&&!p.input().regenerate(),
            p.input().feature().name(),p.input().includeFeatureContext(),p.input().referenceId(),p.input().referenceRevision(),p.input().priorResultId(),p.input().priorRevision(),p.input().priorSummary(),p.input().referenceVersion(),p.input().threadId(),p.input().threadRevision(),p.input().threadSummary());
    }
    public List<View> list(String email){
        var owner=OwnerScope.require(email);reviewRelease(owner);
        var rows=mongo.find(Query.query(scope(owner)).with(Sort.by(Sort.Direction.DESC,"updatedAt")).limit(MAX_RESULTS+1),AiCopilotRecord.class);
        if(rows.size()>MAX_RESULTS||rows.stream().map(AiCopilotRecord::getFingerprint).distinct().count()!=rows.size()||policy.fullInviteConfigured()&&rows.stream().anyMatch(row->!Feature.COPILOT.name().equals(feature(row))))throw CentralAiQuota.unavailable();
        return rows.stream().map(row->checked(owner,row)).filter(row->!Boolean.TRUE.equals(row.getHidden())).map(row->view(row,false)).toList();
    }
    private Lease lease(OwnerScope.Identity owner,CentralAiPolicy.Configuration c,Prompt p){
        synchronized(lock(owner)){
            fresh(owner);
            for(int attempt=0;attempt<3;attempt++){
                var previous=find(owner,p.fingerprint());
                if(previous!=null){
                    if(Boolean.TRUE.equals(previous.getHidden())||Set.of("IN_PROGRESS","UNKNOWN").contains(previous.getStatus())||previous.getOperations().contains(p.input().operationId()))
                        return new Lease(previous,false,!p.input().regenerate()&&previous.getAnswer()!=null);
                    if(previous.getAnswer()!=null&&!p.input().regenerate())return new Lease(previous,false,true);
                    if(p.input().regenerate()&&previous.getAnswer()==null)throw invalid();
                    if(previous.getRevision()>=MAX_REVISION-1||previous.getOperations().size()>=20||previous.getLastAttemptAt().plusSeconds(60).isAfter(Instant.now()))
                        throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Wait before explicitly generating again.");
                    var operations=new ArrayList<>(previous.getOperations());operations.add(p.input().operationId());Instant now=Instant.now();
                    long next=previous.getRevision()+1;
                    var changed=mongo.findAndModify(cas(owner,previous),new Update().set("status","IN_PROGRESS").set("operations",List.copyOf(operations)).set("lastAttemptAt",now)
                        .set("updatedAt",now).set("revision",next),FindAndModifyOptions.options().returnNew(true).upsert(false),AiCopilotRecord.class);
                    if(changed==null)continue;
                    if(!valid(owner,changed)||!previous.getResultId().equals(changed.getResultId())||!p.fingerprint().equals(changed.getFingerprint())||changed.getRevision()!=next||!changed.getOperations().contains(p.input().operationId())||!"IN_PROGRESS".equals(changed.getStatus()))throw CentralAiQuota.unavailable();
                    return new Lease(changed,true,false);
                }
                if(p.input().regenerate())throw invalid();
                for(int n=1;n<=MAX_RESULTS;n++){
                    Instant now=Instant.now();
                    var row=AiCopilotRecord.builder().id(slot(owner,n)).email(owner.email()).ownerAccountId(owner.accountId()).fingerprint(p.fingerprint()).operations(List.of(p.input().operationId()))
                        .resultId(UUID.randomUUID().toString()).revision(1L).status("IN_PROGRESS").model(c.model()).promptVersion(p.input().version()).feature(p.input().feature().name()).language(p.input().language())
                        .createdAt(now).updatedAt(now).lastAttemptAt(now).hidden(false).build();
                    try{return new Lease(checked(owner,mongo.insert(row)),true,false);}
                    catch(DuplicateKeyException occupied){if(find(owner,p.fingerprint())!=null)break;fresh(owner);}
                }
                if(find(owner,p.fingerprint())==null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Private AI history limit reached. Delete an existing saved result before generating a different one.");
            }
            throw CentralAiQuota.unavailable();
        }
    }
    public View generate(String email,GenerateRequest request){
        var owner=OwnerScope.require(email);dispatchRelease(owner);var c=config();integrity.require();var p=build(owner,c,input(request));
        verifyToken(previewSecret,p,request.previewToken(),Instant.now());
        Lease lease=lease(owner,c,p);if(!lease.acquired())return view(lease.row(),lease.cacheHit());
        AiCopilotRecord row=lease.row();
        // No network call unless both durable reservations and current
        // operator attestation succeed. Each lease is invoked at most once.
        String reservation=null;
        try{reservation=quota.reserve(owner.accountId(),c);if(!InterviewPracticeState.validUuid(reservation))throw CentralAiQuota.unavailable();fresh(owner);if(!config().equals(c))throw CentralAiQuota.unavailable();if(!p.fingerprint().equals(build(owner,c,p.input()).fingerprint()))throw AiFeatureContext.changed();}
        catch(ResponseStatusException noSend){if(reservation!=null)resolveQuota(reservation,false);finish(owner,row,"FAILED",null);throw noSend;}
        catch(RuntimeException noSend){if(reservation!=null)resolveQuota(reservation,false);finish(owner,row,"FAILED",null);throw CentralAiQuota.unavailable();}
        CentralAiProvider.Result result=null;String outcome;
        try{
            var received=provider.call(c,p);
            if(received==null||received.inputTokens()<0||received.inputTokens()>CentralAiPolicy.INPUT_RESERVE||received.outputTokens()<0||received.outputTokens()>CentralAiPolicy.OUTPUT_RESERVE)outcome="UNKNOWN";
            else {result=new CentralAiProvider.Result(validateStored(received.answer()),received.inputTokens(),received.outputTokens());outcome="SUCCEEDED";}
        }catch(CentralAiProvider.Unavailable failed){
            outcome=Set.of(CentralAiProvider.Failure.RATE_LIMIT,CentralAiProvider.Failure.UNKNOWN).contains(failed.failure())?"UNKNOWN":"FAILED";
        }catch(RuntimeException unknown){outcome="UNKNOWN";}
        resolveQuota(reservation,"UNKNOWN".equals(outcome));
        // Completion is one exact CAS; failure to save cannot cause another provider request or completion retry.
        return finish(owner,row,outcome,result);
    }
    private void resolveQuota(String reservation,boolean block){try{quota.resolve(reservation,block);}catch(RuntimeException unavailable){/* durable pending marker remains fail closed */}}
    private View finish(OwnerScope.Identity owner,AiCopilotRecord row,String state,CentralAiProvider.Result result){
        fresh(owner);
        Instant now=Instant.now();long revision=row.getRevision()+1;
        Update update=new Update().set("status",state).set("updatedAt",now).set("revision",revision);
        if(result!=null)update.set("answer",result.answer()).set("generatedAt",now).set("inputTokens",result.inputTokens()).set("outputTokens",result.outputTokens());
        var changed=mongo.findAndModify(cas(owner,row),update,FindAndModifyOptions.options().returnNew(true).upsert(false),AiCopilotRecord.class);
        if(changed==null||!valid(owner,changed)||!row.getResultId().equals(changed.getResultId())||!row.getFingerprint().equals(changed.getFingerprint())||changed.getRevision()!=revision||!state.equals(changed.getStatus()))throw CentralAiQuota.unavailable();
        return view(changed,false);
    }
    public void delete(String email,String id,Long expectedRevision){
        var owner=OwnerScope.require(email);if(policy.fullInviteConfigured())reviewRelease(owner);else localOnly();if(!InterviewPracticeState.validUuid(id)||expectedRevision==null||expectedRevision<1||expectedRevision>MAX_REVISION)throw invalid();
        synchronized(lock(owner)){
            fresh(owner);var row=mongo.findOne(byResult(owner,id),AiCopilotRecord.class);
            if(row==null||!valid(owner,row)||!id.equals(row.getResultId())||Boolean.TRUE.equals(row.getHidden())||policy.fullInviteConfigured()&&!Feature.COPILOT.name().equals(feature(row)))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Private AI result not found.");
            if(!expectedRevision.equals(row.getRevision()))throw new ResponseStatusException(HttpStatus.CONFLICT,"AI result changed; refresh first.");
            String status=displayed(row);
            if("IN_PROGRESS".equals(status))throw new ResponseStatusException(HttpStatus.CONFLICT,"Wait until the active generation is resolved.");
            if("UNKNOWN".equals(status)){
                if(row.getRevision()>=MAX_REVISION)throw CentralAiQuota.unavailable();
                // Delete the private content; retain only a bounded noncontent
                // fingerprint tombstone to prevent repeating ambiguous requests.
                var updated=mongo.findAndModify(cas(owner,row),new Update().set("status","UNKNOWN").set("hidden",true).set("answer",null).set("generatedAt",null)
                    .set("inputTokens",null).set("outputTokens",null).set("updatedAt",Instant.now()).set("revision",row.getRevision()+1),
                    FindAndModifyOptions.options().returnNew(true).upsert(false),AiCopilotRecord.class);
                if(updated==null||!valid(owner,updated)||!Boolean.TRUE.equals(updated.getHidden()))throw CentralAiQuota.unavailable();
            }else{
                var result=mongo.remove(cas(owner,row),AiCopilotRecord.class);if(!result.wasAcknowledged()||result.getDeletedCount()!=1)throw CentralAiQuota.unavailable();
            }
        }
    }
    static Answer exportAnswer(Object raw){
        if(!(raw instanceof Map<?,?> map))return null;
        try{
            Object a=map.get("answer"),steps=map.get("nextSteps"),unknown=map.get("uncertainties");
            if(!(a instanceof String)||!(steps instanceof List<?>)||!(unknown instanceof List<?>))return null;
            return decodeAnswer(new tools.jackson.databind.ObjectMapper().writeValueAsString(Map.of("answer",a,"nextSteps",steps,"uncertainties",unknown)));
        }catch(RuntimeException malformed){return null;}
    }
}

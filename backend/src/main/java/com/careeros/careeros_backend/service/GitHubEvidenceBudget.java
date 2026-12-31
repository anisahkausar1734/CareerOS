package com.careeros.careeros_backend.service;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Component
public class GitHubEvidenceBudget {
    private final MongoTemplate mongo;
    private final HostedValidationLedger handover;
    private final HostedFullProviderLedgers fullLedgers;
    private final Clock clock;
    private volatile boolean localFault;
    static final int HOURLY_CAP=12;
    static final String COLLECTION="github_evidence_request_budget";
    @org.springframework.beans.factory.annotation.Autowired
    public GitHubEvidenceBudget(MongoTemplate mongo,HostedValidationLedger handover,HostedFullProviderLedgers fullLedgers){this(mongo,handover,Clock.systemUTC(),fullLedgers);}
    public GitHubEvidenceBudget(MongoTemplate mongo,HostedValidationLedger handover){this(mongo,handover,Clock.systemUTC(),null);}
    GitHubEvidenceBudget(MongoTemplate mongo,HostedValidationLedger handover,Clock clock){this(mongo,handover,clock,null);}
    GitHubEvidenceBudget(MongoTemplate mongo,HostedValidationLedger handover,Clock clock,HostedFullProviderLedgers fullLedgers){this.mongo=mongo;this.handover=handover;this.clock=clock;this.fullLedgers=fullLedgers;}
    public GitHubEvidenceBudget(MongoTemplate mongo){this(mongo,null);}
    public boolean fullInviteConfigured(){return fullLedgers!=null&&fullLedgers.fullConfigured();}
    private HostedValidationLedger fullScope(){
        if(!fullInviteConfigured())throw HostedValidationLedger.unavailable();
        return fullLedgers.select("github",null);
    }
    private static Query byHour(String hour){return Query.query(Criteria.where("_id").is(hour));}
    /** Existing local and synthetic API; full invite MUST use the pending
     * reservation API so an omitted completion path cannot send traffic. */
    public void reserve(){
        if(fullInviteConfigured()||localFault)throw HostedValidationLedger.unavailable();
        Instant now=clock.instant();
        String hour=now.truncatedTo(ChronoUnit.HOURS).toString();
        try{
            boolean hosted=handover!=null&&handover.enabled();
            long floor=0,cap=HOURLY_CAP;
            if(hosted){
                handover.requireProvider("github",now);
                handover.requireGithub(mongo.findOne(byHour(hour),Document.class,COLLECTION),now);
                floor=handover.githubFloor();cap=handover.githubCap();
            }else mongo.upsert(byHour(hour),new Update().setOnInsert("count",0L),COLLECTION);
            var criteria=Criteria.where("_id").is(hour).and("count").lt(cap);
            if(hosted)criteria.gte(floor);
            // A handover from full invite may carry a durable restriction or
            // an unresolved request. Missing legacy blocked fields are okay;
            // never bypass a recorded boolean block/pending state.
            Query query=Query.query(criteria.and("pendingId").is(null).and("pendingAt").is(null))
                .addCriteria(new Criteria().orOperator(Criteria.where("blocked").exists(false),Criteria.where("blocked").is(false)));
            var result=mongo.updateFirst(query,new Update().inc("count",1L),Document.class,COLLECTION);
            if(hosted&&!result.wasAcknowledged())throw HostedValidationLedger.unavailable();
            if(result.getModifiedCount()!=1L)throw exhausted();
            if(hosted)handover.requireProvider("github",clock.instant());
        }catch(ResponseStatusException e){throw e;}catch(RuntimeException e){throw unavailable();}
    }
    /** Charge and persist a pending UUID BEFORE each physical full-invite
     * request. No init or rollover. A crash leaves a durable pending block. */
    public String reserveForRequest(){
        if(localFault)throw unavailable();
        var ledger=fullScope();Instant now=clock.instant();
        ledger.requireProvider("github",now);
        String hour=ledger.githubHourId();
        try{
            var row=mongo.findOne(byHour(hour),Document.class,COLLECTION);
            ledger.requireGithub(row,now);
            String reservation=UUID.randomUUID().toString();
            Query query=Query.query(Criteria.where("_id").is(hour).and("count").gte(ledger.githubFloor()).lt(ledger.githubCap())
                .and("blocked").is(false).and("pendingId").is(null).and("pendingAt").is(null));
            var updated=mongo.updateFirst(query,new Update().inc("count",1L).set("pendingId",reservation).set("pendingAt",Date.from(now)),Document.class,COLLECTION);
            if(!updated.wasAcknowledged())throw unavailable();
            if(updated.getModifiedCount()!=1L)throw exhausted();
            // If expiry/headroom disappears after reservation, leave pending;
            // do not authorize transport or automatically refund the attempt.
            ledger.requireProvider("github",clock.instant());
            return reservation;
        }catch(ResponseStatusException known){throw known;}catch(RuntimeException failure){throw unavailable();}
    }
    /** Clear exactly the charged reservation on known completion, or persist
     * a provider restriction/ambiguous outcome. May resolve after expiry. */
    public void completeRequest(String reservation,boolean block){
        if(!InterviewPracticeState.validUuid(reservation))throw unavailable();
        var ledger=fullScope();
        try{
            Update update=new Update().unset("pendingId").unset("pendingAt");
            if(block)update.set("blocked",true);
            var result=mongo.updateFirst(Query.query(Criteria.where("_id").is(ledger.githubHourId()).and("pendingId").is(reservation)),update,Document.class,COLLECTION);
            if(!result.wasAcknowledged()||result.getModifiedCount()!=1L)throw unavailable();
        }catch(RuntimeException failure){localFault=true;throw unavailable();}
    }
    private static ResponseStatusException exhausted(){return new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Shared GitHub evidence request budget used or restricted. Verify the provider before another request.");}
    private static ResponseStatusException unavailable(){return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"GitHub request budget unavailable; no new request was authorized.");}
}

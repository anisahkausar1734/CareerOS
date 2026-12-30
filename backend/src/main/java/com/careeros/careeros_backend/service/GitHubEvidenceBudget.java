package com.careeros.careeros_backend.service;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.time.Clock;
import java.time.temporal.ChronoUnit;

@Component
public class GitHubEvidenceBudget {
    private final MongoTemplate mongo;
    private final HostedValidationLedger handover;
    private final Clock clock;
    static final int HOURLY_CAP=12;
    private static final String COLLECTION="github_evidence_request_budget";
    @org.springframework.beans.factory.annotation.Autowired
    public GitHubEvidenceBudget(MongoTemplate mongo,HostedValidationLedger handover){this(mongo,handover,Clock.systemUTC());}
    GitHubEvidenceBudget(MongoTemplate mongo,HostedValidationLedger handover,Clock clock){this.mongo=mongo;this.handover=handover;this.clock=clock;}
    public GitHubEvidenceBudget(MongoTemplate mongo){this(mongo,null);}
    public void reserve(){
        Instant now=clock.instant();
        String hour=now.truncatedTo(ChronoUnit.HOURS).toString();
        try{
            boolean hosted=handover!=null&&handover.enabled();
            long floor=0,cap=HOURLY_CAP;
            if(hosted){
                handover.requireProvider("github",now);
                handover.requireGithub(mongo.findOne(Query.query(Criteria.where("_id").is(hour)),Document.class,COLLECTION),now);
                floor=handover.githubFloor();cap=handover.githubCap();
            }else mongo.upsert(Query.query(Criteria.where("_id").is(hour)),new Update().setOnInsert("count",0L),COLLECTION);
            var criteria=Criteria.where("_id").is(hour).and("count").lt(cap);
            if(hosted)criteria.gte(floor);
            var result=mongo.updateFirst(Query.query(criteria),new Update().inc("count",1L),Document.class,COLLECTION);
            if(hosted&&!result.wasAcknowledged())throw HostedValidationLedger.unavailable();
            if(result.getModifiedCount()!=1L)
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Shared GitHub evidence request budget used. Try next UTC hour.");
            if(hosted)handover.requireProvider("github",clock.instant());
        }catch(ResponseStatusException e){throw e;}catch(RuntimeException e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"GitHub request budget unavailable; no request was sent.");}
    }
}

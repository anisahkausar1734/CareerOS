package com.careeros.careeros_backend.service;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Component
public class GitHubEvidenceBudget {
    private final MongoTemplate mongo;
    static final int HOURLY_CAP=12;
    private static final String COLLECTION="github_evidence_request_budget";
    public GitHubEvidenceBudget(MongoTemplate mongo){this.mongo=mongo;}
    public void reserve(){
        String hour=Instant.now().truncatedTo(ChronoUnit.HOURS).toString();
        try{
            mongo.upsert(Query.query(Criteria.where("_id").is(hour)),new Update().setOnInsert("count",0L),COLLECTION);
            if(mongo.updateFirst(Query.query(Criteria.where("_id").is(hour).and("count").lt(HOURLY_CAP)),new Update().inc("count",1L),Document.class,COLLECTION).getModifiedCount()!=1L)
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Shared GitHub evidence request budget used. Try next UTC hour.");
        }catch(ResponseStatusException e){throw e;}catch(RuntimeException e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"GitHub request budget unavailable; no request was sent.");}
    }
}

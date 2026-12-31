package com.careeros.careeros_backend.security;
import com.careeros.careeros_backend.model.AuthRateWindow;
import com.careeros.careeros_backend.service.HostedBetaMailLedger;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Component;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.time.Duration;
@Component
public class AuthRateStore{
    private final MongoTemplate mongo;
    private final com.careeros.careeros_backend.service.HostedValidationLedger handover;
    private final HostedBetaMailLedger betaMail;
    @org.springframework.beans.factory.annotation.Autowired
    public AuthRateStore(MongoTemplate mongo,com.careeros.careeros_backend.service.HostedValidationLedger handover,HostedBetaMailLedger betaMail){this.mongo=mongo;this.handover=handover;this.betaMail=betaMail;}
    public AuthRateStore(MongoTemplate mongo,com.careeros.careeros_backend.service.HostedValidationLedger handover){this(mongo,handover,null);}
    public AuthRateStore(MongoTemplate mongo){this(mongo,null);}
    public void reserve(String key,long limit,Duration duration){
        reserveAt(key,limit,duration,Instant.now());
    }
    void reserveAt(String key,long limit,Duration duration,Instant now){
        long length=duration.toSeconds(), epoch=now.getEpochSecond(), start=(epoch/length)*length;
        String id=AuthDigests.sha256(key+"|"+start+"|"+length);
        try{
            boolean globalMail=com.careeros.careeros_backend.service.HostedValidationLedger.mailBudgetKey(key);
            boolean hostedMail=handover!=null&&handover.enabled()&&globalMail;
            boolean beta=betaMail!=null&&betaMail.enabled()&&globalMail;
            if(hostedMail&&beta)throw HostedBetaMailLedger.unavailable();
            long floor=0,cap=limit;
            if(hostedMail){
                handover.requireProvider("mail",now);
                handover.requireMail(mongo.findOne(Query.query(Criteria.where("_id").is(id)),org.bson.Document.class,"auth_rate_windows"),key,id,limit,length,now);
                floor=handover.mailFloor(key);cap=handover.mailCap(key,limit);
            }else if(beta){
                betaMail.requireActive(now);
                betaMail.requireMail(mongo.findOne(Query.query(Criteria.where("_id").is(id)),org.bson.Document.class,"auth_rate_windows"),key,id,limit,length,now);
                floor=betaMail.floor(key,now);cap=betaMail.cap(key,limit,now);
            }else try {
                mongo.upsert(Query.query(Criteria.where("_id").is(id)),new Update().setOnInsert("count",0L).setOnInsert("expiresAt",Instant.ofEpochSecond(start+length+3600)),AuthRateWindow.class);
            } catch(DuplicateKeyException concurrentCreation) {
                // Two processes can create the identical deterministic bucket concurrently.
                // The winner's counter must still be charged by the conditional atomic update below.
            }
            var criteria=Criteria.where("_id").is(id).and("count").lt(cap);
            if(hostedMail||beta)criteria=criteria.gte(floor).and("expiresAt").is(Instant.ofEpochSecond(start+length+3600));
            var result=mongo.updateFirst(Query.query(criteria),new Update().inc("count",1L),AuthRateWindow.class);
            if(beta&&!result.wasAcknowledged())throw HostedBetaMailLedger.unavailable();
            if(hostedMail&&!result.wasAcknowledged())throw com.careeros.careeros_backend.service.HostedValidationLedger.unavailable();
            long changed=result.getModifiedCount();
            if(hostedMail)handover.requireProvider("mail",Instant.now());
            if(beta)betaMail.requireActive(Instant.now());
            if(changed!=1L)throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Too many attempts; try again later.");
        }catch(ResponseStatusException e){throw e;}catch(RuntimeException e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Account request limiting unavailable. Try again later.");}
    }
}

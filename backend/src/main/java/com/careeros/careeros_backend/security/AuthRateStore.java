package com.careeros.careeros_backend.security;
import com.careeros.careeros_backend.model.AuthRateWindow;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.time.Duration;
@Component
public class AuthRateStore{
    private final MongoTemplate mongo;
    public AuthRateStore(MongoTemplate mongo){this.mongo=mongo;}
    public void reserve(String key,long limit,Duration duration){
        long length=duration.toSeconds(), epoch=Instant.now().getEpochSecond(), start=(epoch/length)*length;
        String id=AuthDigests.sha256(key+"|"+start+"|"+length);
        try{
            mongo.upsert(Query.query(Criteria.where("_id").is(id)),new Update().setOnInsert("count",0L).setOnInsert("expiresAt",Instant.ofEpochSecond(start+length+3600)),AuthRateWindow.class);
            long changed=mongo.updateFirst(Query.query(Criteria.where("_id").is(id).and("count").lt(limit)),new Update().inc("count",1L),AuthRateWindow.class).getModifiedCount();
            if(changed!=1L)throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Too many attempts; try again later.");
        }catch(ResponseStatusException e){throw e;}catch(RuntimeException e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Account request limiting unavailable. Try again later.");}
    }
}

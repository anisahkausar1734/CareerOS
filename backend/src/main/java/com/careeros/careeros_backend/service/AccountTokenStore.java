package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.AccountToken;
import com.careeros.careeros_backend.security.AuthDigests;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Component;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
@Component
public class AccountTokenStore{
    private final MongoTemplate mongo;
    public AccountTokenStore(MongoTemplate mongo){this.mongo=mongo;}
    public void issue(String email,String accountId,String purpose,String digest,long authVersion,Instant expiry){
        String key=AuthDigests.sha256(email+"|"+purpose);
        mongo.save(new AccountToken(key,email,accountId,purpose,digest,authVersion,expiry));
    }
    public Optional<AccountToken> consume(String purpose,String digest,Instant now,Set<String> approved){
        if(approved.isEmpty())return Optional.empty();
        return Optional.ofNullable(mongo.findAndRemove(Query.query(Criteria.where("purpose").is(purpose).and("digest").is(digest).and("expiresAt").gt(now).and("email").in(approved)),AccountToken.class));
    }
    public Optional<AccountToken> consume(String purpose,String digest,Instant now){
        return Optional.ofNullable(mongo.findAndRemove(Query.query(Criteria.where("purpose").is(purpose).and("digest").is(digest).and("expiresAt").gt(now)),AccountToken.class));
    }
}

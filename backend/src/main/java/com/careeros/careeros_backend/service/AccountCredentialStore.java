package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.User;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;
@Component
public class AccountCredentialStore {
    private final MongoTemplate mongo;
    public AccountCredentialStore(MongoTemplate mongo){this.mongo=mongo;}
    public static long version(User u){return u.getAuthVersion()==null?0L:u.getAuthVersion();}
    public boolean replace(String id,long expected,String hash,boolean verify){
        Criteria version=expected==0?new Criteria().orOperator(Criteria.where("authVersion").is(0L),Criteria.where("authVersion").is(null)):Criteria.where("authVersion").is(expected);
        Query query=Query.query(new Criteria().andOperator(Criteria.where("_id").is(id),Criteria.where("isActive").is(true),version));
        Update update=new Update().set("password",hash).set("authVersion",expected+1).set("updatedAt",LocalDateTime.now());
        if(verify)update.set("isEmailVerified",true);
        return mongo.updateFirst(query,update,User.class).getModifiedCount()==1L;
    }
}

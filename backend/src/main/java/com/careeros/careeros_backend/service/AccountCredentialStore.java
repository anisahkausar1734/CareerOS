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
    /** Confirm actual mailbox-controller consent and a corrected display name in the same
     * atomic initial credential write. The signup attestation remains unchanged. */
    public boolean confirmEmailAllowlisted(User observed,long expected,String hash,String name,String privacyVersion,java.time.Instant consent){
        if(observed==null||observed.getId()==null||observed.getEmail()==null||observed.getPassword()==null||observed.getPassword().isBlank()||
            observed.getBetaSignupAttestedAt()==null||expected!=0L||hash==null||hash.isBlank()||consent==null||consent.isBefore(observed.getBetaSignupAttestedAt()))return false;
        Query query=Query.query(Criteria.where("_id").is(observed.getId()).and("email").is(observed.getEmail()).and("password").is(observed.getPassword()).and("authVersion").is(expected)
            .and("isActive").is(true).and("isEmailVerified").is(false).and("deletionPending").is(false).and("role").is("STUDENT").and("ownershipSchema").is(1)
            .and("betaPrivacyVersion").is(privacyVersion).and("betaSignupAttestedAt").is(observed.getBetaSignupAttestedAt()).and("betaAdultAcceptedAt").is(null).and("betaConsentAt").is(null));
        Update update=new Update().set("password",hash).set("authVersion",expected+1).set("updatedAt",LocalDateTime.now()).set("isEmailVerified",true)
            .set("fullName",name).set("betaAdultAcceptedAt",consent).set("betaConsentAt",consent);
        return mongo.updateFirst(query,update,User.class).getModifiedCount()==1L;
    }
    public boolean replace(String id,long expected,String hash,boolean verify){
        Criteria version=expected==0?new Criteria().orOperator(Criteria.where("authVersion").is(0L),Criteria.where("authVersion").is(null)):Criteria.where("authVersion").is(expected);
        Query query=Query.query(new Criteria().andOperator(Criteria.where("_id").is(id),Criteria.where("isActive").is(true),version));
        Update update=new Update().set("password",hash).set("authVersion",expected+1).set("updatedAt",LocalDateTime.now());
        if(verify)update.set("isEmailVerified",true);
        return mongo.updateFirst(query,update,User.class).getModifiedCount()==1L;
    }
}

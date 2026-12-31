package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.security.OwnerScope;
import java.util.List;
import org.bson.Document;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Durable full-invite-only owner-bounded creation attempts. Charge before
 * insert; never refund, upsert on mutation, or silently adopt existing rows.
 * The only initializer is a new owner's demonstrably empty collection. */
final class FullInviteCreationBudget {
    static final String COLLECTION="beta_owned_creation_limits";
    static final String PROJECTS="projects",APPLICATIONS="applications";
    static final int PROJECT_LIMIT=50, APPLICATION_LIMIT=100;
    private FullInviteCreationBudget(){}
    static boolean active(CentralAiPolicy policy,OwnerScope.Identity owner){
        if(policy==null||!policy.fullInviteConfigured())return false;
        if(!policy.fullInviteFor(owner.email())||owner.legacyUnboundAllowed())throw unavailable();
        return true;
    }
    static int limit(String resource){
        return switch(resource){case PROJECTS->PROJECT_LIMIT;case APPLICATIONS->APPLICATION_LIMIT;default->throw unavailable();};
    }
    static <T> List<T> boundedList(MongoTemplate mongo,OwnerScope.Identity owner,Class<T> type,String resource){
        if(owner.legacyUnboundAllowed())throw unavailable();
        int cap=limit(resource);
        try{
            var rows=mongo.find(Query.query(Criteria.where("email").is(owner.email()).and("ownerAccountId").is(owner.accountId())).limit(cap+1),type);
            if(rows==null||rows.size()>cap)throw unavailable();
            return rows;
        }catch(ResponseStatusException known){throw known;}catch(RuntimeException failure){throw unavailable();}
    }
    private static String id(OwnerScope.Identity owner,String resource){return "beta-create:"+resource+":"+owner.accountId();}
    private static Criteria scope(OwnerScope.Identity owner,String resource){
        return Criteria.where("_id").is(id(owner,resource)).and("email").is(owner.email()).and("ownerAccountId").is(owner.accountId()).and("resource").is(resource);
    }
    static void reserve(MongoTemplate mongo,OwnerScope.Identity owner,String resource,int liveRows){
        int cap=limit(resource);
        if(owner.legacyUnboundAllowed()||liveRows<0||liveRows>cap)throw unavailable();
        try{
            Query exact=Query.query(scope(owner,resource));
            Document row=mongo.findOne(exact,Document.class,COLLECTION);
            if(row==null){
                // An absent counter for existing records is not a new owner;
                // block until independently reconciled. A delete never resets it.
                if(liveRows!=0)throw unavailable();
                try{mongo.insert(new Document("_id",id(owner,resource)).append("email",owner.email()).append("ownerAccountId",owner.accountId()).append("resource",resource).append("count",0L),COLLECTION);}
                catch(DuplicateKeyException concurrent){}
                row=mongo.findOne(exact,Document.class,COLLECTION);
            }
            long count=validated(row,owner,resource,liveRows);
            if(count>=cap)throw exhausted();
            var result=mongo.updateFirst(Query.query(scope(owner,resource).and("count").gte((long)liveRows).lt((long)cap)),new Update().inc("count",1L),Document.class,COLLECTION);
            if(!result.wasAcknowledged())throw unavailable();
            if(result.getModifiedCount()!=1){
                long current=validated(mongo.findOne(exact,Document.class,COLLECTION),owner,resource,liveRows);
                if(current>=cap)throw exhausted();
                throw unavailable();
            }
        }catch(ResponseStatusException known){throw known;}catch(RuntimeException failure){throw unavailable();}
    }
    private static long validated(Document row,OwnerScope.Identity owner,String resource,int liveRows){
        if(row==null||!id(owner,resource).equals(row.get("_id"))||!owner.email().equals(row.get("email"))||
            !owner.accountId().equals(row.get("ownerAccountId"))||!resource.equals(row.get("resource"))||
            !(row.get("count") instanceof Integer||row.get("count") instanceof Long))throw unavailable();
        long count=((Number)row.get("count")).longValue();
        if(count<liveRows||count>limit(resource))throw unavailable();
        return count;
    }
    static ResponseStatusException unavailable(){return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Private workspace storage capacity is unavailable.");}
    private static ResponseStatusException exhausted(){return new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"This invite workspace has used its bounded creation allowance.");}
}

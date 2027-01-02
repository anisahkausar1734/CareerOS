package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.security.OwnerScope;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Narrow invite-beta own export. No credentials, token/claim ledgers, uploaded docs,
 * legacy unbound records, arbitrary fields, or operator routes. Account erasure is
 * deliberately an offline/quiesced operation, never called by this class. */
public final class HostedBetaDataLifecycle {
    private HostedBetaDataLifecycle(){}
    private record Scope(String collection,List<String> fields,int limit){}
    private static final List<Scope> SCOPES=List.of(
        new Scope("users",List.of("email","fullName","isEmailVerified","createdAt","updatedAt","betaPrivacyVersion","betaAdultAcceptedAt","betaConsentAt"),1),
        new Scope("student_profiles",List.of("fullName","degree","branch","currentYear","graduationYear","dreamRole","exploring","nextGoal","nextGoals","weeklyHours","skills"),1),
        new Scope("local_roadmap_completions",List.of("targetRole","milestoneId"),250)
    );
    private static ResponseStatusException unavailable(){return new ResponseStatusException(HttpStatus.CONFLICT,"Invite beta export ownership or record bounds could not be confirmed.");}
    static Map<String,Object> export(MongoTemplate mongo,OwnerScope.Identity owner){
        if(owner.legacyUnboundAllowed())throw unavailable();
        Map<String,Object> output=new LinkedHashMap<>();
        for(Scope scope:SCOPES){
            boolean account=scope.collection().equals("users");
            Object storedId=ObjectId.isValid(owner.accountId())?new ObjectId(owner.accountId()):owner.accountId();
            Criteria match=account?Criteria.where("_id").is(storedId).and("email").is(owner.email()):Criteria.where("email").is(owner.email()).and("ownerAccountId").is(owner.accountId());
            Query query=Query.query(match).limit(scope.limit()+1);
            query.fields().include("email");
            scope.fields().forEach(query.fields()::include);
            if(account)query.fields().include("_id").include("authVersion").include("ownershipSchema").include("isActive").include("deletionPending");
            else query.fields().exclude("_id").include("ownerAccountId");
            List<Document> rows=mongo.find(query,Document.class,scope.collection());
            if(rows==null||rows.size()>scope.limit()||account&&rows.size()!=1)throw unavailable();
            List<Map<String,Object>> view=new ArrayList<>();
            for(Document row:rows){
                if(row==null||!owner.email().equals(row.get("email")))throw unavailable();
                if(account){
                    Object id=row.get("_id"),version=row.get("authVersion"),schema=row.get("ownershipSchema");
                    if(id==null||!owner.accountId().equals(id.toString())||!(version instanceof Number n)||n.longValue()!=owner.authVersion()||
                      !(schema instanceof Number ns)||ns.intValue()!=OwnerScope.CURRENT_SCHEMA||!Boolean.TRUE.equals(row.get("isActive"))||Boolean.TRUE.equals(row.get("deletionPending"))||
                      !Boolean.TRUE.equals(row.get("isEmailVerified"))||!"beta-v1".equals(row.get("betaPrivacyVersion"))||
                      row.get("betaAdultAcceptedAt")==null||!row.get("betaAdultAcceptedAt").equals(row.get("betaConsentAt")))throw unavailable();
                }else if(!owner.accountId().equals(row.get("ownerAccountId")))throw unavailable();
                Map<String,Object> sanitized=new LinkedHashMap<>();
                for(String field:scope.fields()){
                    Object value=row.get(field);
                    if(value==null)continue;
                    if(value instanceof String s&&s.length()<=512)sanitized.put(field,s);
                    else if(value instanceof Integer||value instanceof Long||value instanceof Boolean)sanitized.put(field,value);
                    else if(value instanceof Date||value instanceof Instant||value instanceof LocalDateTime)sanitized.put(field,value);
                    else if(value instanceof List<?> list&&list.size()<=80&&list.stream().allMatch(x->x instanceof String s&&s.length()<=150))sanitized.put(field,List.copyOf(list));
                    else throw unavailable();
                }
                view.add(Collections.unmodifiableMap(sanitized));
            }
            output.put(scope.collection(),List.copyOf(view));
        }
        // Recheck current account after child reads; fail if consent/account changed mid-export.
        Query fresh=Query.query(Criteria.where("_id").is(ObjectId.isValid(owner.accountId())?new ObjectId(owner.accountId()):owner.accountId()).and("email").is(owner.email()).and("isActive").is(true).and("authVersion").is(owner.authVersion()).and("ownershipSchema").is(OwnerScope.CURRENT_SCHEMA).and("deletionPending").ne(true));
        if(!mongo.exists(fresh,"users"))throw unavailable();
        output.put("scope","Selected invite-beta active account fields, low-data profile, checked learning milestones; the skill comparison is derived, not saved. This is your own data export, not a database backup. Private documents and authentication secrets are not included.");
        return Collections.unmodifiableMap(output);
    }
}

package com.careeros.careeros_backend.service;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;

/** Verify actual unique owner/fingerprint and existing TTL index definitions.
 * Never create them automatically or sample private records. Fail closed. */
@Component @RequiredArgsConstructor
public class CentralAiIntegrity {
    private final MongoTemplate mongo;
    private List<Document> indexes(String collection){return mongo.getCollection(collection).listIndexes().maxTime(5,TimeUnit.SECONDS).into(new ArrayList<>());}
    public void require(){
        try{
            if(indexes("career_ai_copilot_results").stream().noneMatch(CentralAiIntegrity::uniqueFingerprint)||
                indexes("auth_rate_windows").stream().noneMatch(CentralAiIntegrity::ttlWindow))throw CentralAiQuota.unavailable();
        }catch(RuntimeException invalid){throw CentralAiQuota.unavailable();}
    }
    static boolean uniqueFingerprint(Document index){
        if(!plain(index)||!Boolean.TRUE.equals(index.get("unique"))||!(index.get("key") instanceof Document key)||key.size()!=3||!key.keySet().equals(Set.of("email","ownerAccountId","fingerprint")))return false;
        return key.values().stream().allMatch(x->x instanceof Number n&&(n.doubleValue()==1||n.doubleValue()==-1));
    }
    static boolean ttlWindow(Document index){
        if(!plain(index)||!(index.get("key") instanceof Document key)||key.size()!=1||!(key.get("expiresAt") instanceof Number direction)||direction.doubleValue()!=1)return false;
        return index.get("expireAfterSeconds") instanceof Number n&&n.doubleValue()==0;
    }
    private static boolean plain(Document index){return index!=null&&!index.containsKey("partialFilterExpression")&&!Boolean.TRUE.equals(index.get("sparse"))&&!index.containsKey("collation");}
}

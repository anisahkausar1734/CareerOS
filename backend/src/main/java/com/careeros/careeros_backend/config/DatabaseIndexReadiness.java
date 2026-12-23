package com.careeros.careeros_backend.config;

import org.bson.Document;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.function.Function;
import java.util.concurrent.TimeUnit;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.HashSet;
import org.springframework.core.env.Environment;

/**
 * Opt-in operator preflight, read-only: check actual Mongo index definitions.
 * No data/document sampling, index mutation, URI, credential, or record values in output.
 * The application fails startup if an essential integrity/TTL index is absent.
 * Closed pilot default remains unchanged; this is not public readiness assurance.
 */
@Configuration(proxyBeanMethods=false)
@ConditionalOnProperty(name="careeros.ops.preflight-on-start",havingValue="true")
public class DatabaseIndexReadiness {
    record Requirement(String collection,String field,boolean ttl) {
        String checkId(){return collection+"."+field+(ttl?":ttl-zero":":unique");}
    }
    static final List<Requirement> REQUIRED=List.of(
        new Requirement("users","email",false),
        new Requirement("student_profiles","email",false),
        new Requirement("resumes","email",false),
        new Requirement("skill_gap_analysis","email",false),
        new Requirement("account_tokens","digest",false),
        new Requirement("account_tokens","expiresAt",true),
        new Requirement("auth_rate_windows","expiresAt",true)
    );
    static List<String> missing(Function<String,List<Document>> load) {
        Map<String,List<Document>> byCollection=new LinkedHashMap<>();
        List<String> failed=new ArrayList<>();
        for(Requirement requirement:REQUIRED){
            List<Document> indexes=byCollection.computeIfAbsent(requirement.collection(),name->{
                List<Document> all=load.apply(name);
                return all==null?List.of():all;
            });
            if(indexes.stream().noneMatch(index->matches(requirement,index)))
                failed.add(requirement.checkId());
        }
        return List.copyOf(failed);
    }
    static boolean matches(Requirement requirement,Document index){
        if(index==null||index.containsKey("partialFilterExpression")||Boolean.TRUE.equals(index.get("sparse")))return false;
        Object rawKey=index.get("key");
        if(!(rawKey instanceof Document key)||key.size()!=1||!(key.get(requirement.field()) instanceof Number direction))return false;
        if(requirement.ttl()?direction.intValue()!=1:direction.intValue()!=1&&direction.intValue()!=-1)return false;
        if(requirement.ttl()){
            Object expiry=index.get("expireAfterSeconds");
            return expiry instanceof Number seconds&&seconds.doubleValue()==0.0;
        }
        return Boolean.TRUE.equals(index.get("unique"));
    }
    /** Require explicit bounded connection, selection and socket limits in opt-in preflight mode. */
    static void validateTimeouts(String mongoUri){
        try{
            String query=URI.create(mongoUri).getRawQuery();
            Set<String> required=new HashSet<>(Set.of("serverselectiontimeoutms","connecttimeoutms","sockettimeoutms"));
            Set<String> seen=new HashSet<>();
            if(query!=null)for(String parameter:query.split("&")){
                int split=parameter.indexOf('=');
                if(split<=0)throw new IllegalArgumentException();
                String name=URLDecoder.decode(parameter.substring(0,split),StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
                if(!seen.add(name))throw new IllegalArgumentException();
                if(required.contains(name)){
                    int duration=Integer.parseInt(URLDecoder.decode(parameter.substring(split+1),StandardCharsets.UTF_8));
                    if(duration<1000||duration>10000)throw new IllegalArgumentException();
                    required.remove(name);
                }
            }
            if(!required.isEmpty())throw new IllegalArgumentException();
        }catch(RuntimeException ignored){throw new IllegalStateException("CAREEROS_DB_PREFLIGHT_TIMEOUTS: configure 1000–10000 ms selection, connect and socket limits");}
    }
    @Bean ApplicationRunner verifyEssentialIndexes(MongoTemplate mongo,Environment env){
        return args->{
            String current=env.getProperty("spring.mongodb.uri");String legacy=env.getProperty("spring.data.mongodb.uri");
            if(current!=null&&legacy!=null&&!current.equals(legacy))throw new IllegalStateException("CAREEROS_DB_PREFLIGHT_CONFIG: conflicting database configuration");
            validateTimeouts(current!=null?current:legacy);
            final List<String> failed;
            try {
                // Driver connect/server selection timeouts are bounded by the operator's isolated DB URI.
                // No command payloads, credentials or index contents are logged.
                failed=missing(collection->mongo.getCollection(collection).listIndexes().maxTime(5,TimeUnit.SECONDS).into(new ArrayList<>()));
            }catch(RuntimeException ignored){
                throw new IllegalStateException("CAREEROS_DB_PREFLIGHT_UNAVAILABLE: cannot inspect required indexes");
            }
            if(!failed.isEmpty())
                throw new IllegalStateException("CAREEROS_DB_PREFLIGHT_FAILED: "+String.join(", ",failed));
            // Only fixed, non-PII evidence is logged.
            java.util.logging.Logger.getLogger(DatabaseIndexReadiness.class.getName()).info("CAREEROS_DB_PREFLIGHT_OK: essential unique and TTL indexes observed");
        };
    }
}

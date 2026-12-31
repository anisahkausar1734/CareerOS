package com.careeros.careeros_backend.service;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.CountOptions;
import org.bson.Document;
import org.bson.types.ObjectId;
import tools.jackson.databind.ObjectMapper;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Read-only maintenance tool, compiled ONLY with tests, using the ordinary Mongo driver and the existing pure planner. */
final class HostedBetaInventoryDriver {
    private static final Map<String,Integer> BOUNDS=Map.of("users",5,"student_profiles",5,"local_roadmap_completions",1250,"account_tokens",200,"beta_invitation_claims",5,"auth_rate_windows",5000);
    private static final List<String> CHILDREN=List.of("student_profiles","local_roadmap_completions","account_tokens");
    private static final ObjectMapper JSON=new ObjectMapper();
    static void refuse(String code){throw new IllegalStateException("BETA_CLEANUP_REFUSED:"+code);}
    private static String string(Object value,int max){if(value==null)return null;if(!(value instanceof String s)||s.length()>max)refuse("INVALID_FIELD");return (String)value;}
    private static String id(Object value){return value instanceof ObjectId oid?oid.toHexString():string(value,256);}
    private static Object date(Object value){return value instanceof Date d?d.toInstant().toString():null;}
    private static Object integer(Object value){return value instanceof Integer||value instanceof Long?value:null;}
    static Map<?,?> inspect(MongoDatabase db,String expected,String owner,long version,boolean quiesced){
        if(expected==null||!expected.matches("careeros_hosted_beta_[a-z0-9_]{3,17}")||!expected.equals(db.getName())||owner==null||!owner.matches("[a-f0-9]{24}")||version<1||version>999999999999L)refuse("TARGET_CONFIG");
        Map<String,Object> counts=new LinkedHashMap<>(),rows=new LinkedHashMap<>();
        try{
            for(Document info:db.listCollections().batchSize(20)){
                if(counts.size()>=128||!"collection".equals(info.getString("type")))refuse("UNKNOWN_COLLECTION");
                String name=string(info.get("name"),256); if(name==null||counts.containsKey(name))refuse("UNKNOWN_COLLECTION");
                int cap=BOUNDS.getOrDefault(name,0);
                long count=db.getCollection(name).countDocuments(new Document(),new CountOptions().limit(cap+1));
                counts.put(name,count);
            }
            for(String name:List.of("users","student_profiles","local_roadmap_completions","account_tokens")){
                boolean user=name.equals("users"),token=name.equals("account_tokens");
                Document projection=new Document("_id",1).append("email",1);
                if(user)for(String f:List.of("role","ownershipSchema","authVersion","isActive","deletionPending","betaPrivacyVersion","betaAdultAcceptedAt","betaConsentAt"))projection.append(f,1);
                else projection.append(token?"accountId":"ownerAccountId",1);
                List<Map<String,Object>> list=new ArrayList<>();
                for(Document r:db.getCollection(name).find().projection(projection).limit(BOUNDS.get(name)+1).batchSize(20)){
                    Map<String,Object> row=new LinkedHashMap<>(); row.put("id",user&&!(r.get("_id") instanceof ObjectId)?null:id(r.get("_id")));row.put("email",string(r.get("email"),254));
                    if(user){row.put("role",string(r.get("role"),32));row.put("ownershipSchema",integer(r.get("ownershipSchema")));row.put("authVersion",integer(r.get("authVersion")));row.put("active",r.get("isActive") instanceof Boolean?r.get("isActive"):null);row.put("pending",r.get("deletionPending") instanceof Boolean?r.get("deletionPending"):null);row.put("privacyVersion",string(r.get("betaPrivacyVersion"),32));row.put("consentAt",date(r.get("betaConsentAt")));row.put("adultAt",date(r.get("betaAdultAcceptedAt")));}
                    else row.put(token?"accountId":"ownerAccountId",string(r.get(token?"accountId":"ownerAccountId"),256));
                    list.add(row);
                }
                rows.put(name,list);
            }
            var payload=Map.of("inventory",Map.of("database",db.getName(),"counts",counts,"rows",rows),"options",Map.of("expectedDb",expected,"ownerId",owner,"authVersion",version,"quiesced",quiesced));
            return invokePlanner(payload);
        }catch(IllegalStateException e){if(e.getMessage()!=null&&e.getMessage().matches("BETA_CLEANUP_REFUSED:[A-Z_]+"))throw e;refuse("DATABASE_OR_ADAPTER");return null;}catch(RuntimeException e){refuse("DATABASE_OR_ADAPTER");return null;}
    }
    static Map<?,?> invokePlanner(Map<?,?> payload){
        Process process=null;
        try{
            Path bridge=Path.of("..","scripts","hosted_beta_inventory_node.cjs").toAbsolutePath().normalize();
            if(!Files.isRegularFile(bridge))refuse("PLANNER_UNAVAILABLE");
            byte[] input=JSON.writeValueAsBytes(payload);if(input.length>2*1024*1024)refuse("INPUT_BOUND");
            process=new ProcessBuilder("node",bridge.toString()).redirectErrorStream(true).start();
            try(var out=process.getOutputStream()){out.write(input);}
            if(!process.waitFor(20,TimeUnit.SECONDS)){process.destroyForcibly();refuse("PLANNER_TIMEOUT");}
            String response=new String(process.getInputStream().readNBytes(16385),StandardCharsets.UTF_8).strip();
            if(process.exitValue()!=0){if(response.matches("BETA_CLEANUP_REFUSED:[A-Z_]+"))throw new IllegalStateException(response);refuse("PLANNER_UNAVAILABLE");}
            if(response.length()>16384)refuse("PLANNER_UNAVAILABLE");
            Map<?,?> result=JSON.readValue(response,Map.class);if(!"READ_ONLY_INVENTORY_OK".equals(result.get("status")))refuse("PLANNER_UNAVAILABLE");return result;
        }catch(IllegalStateException e){throw e;}catch(Exception e){refuse("PLANNER_UNAVAILABLE");return null;}finally{if(process!=null&&process.isAlive())process.destroyForcibly();}
    }
}

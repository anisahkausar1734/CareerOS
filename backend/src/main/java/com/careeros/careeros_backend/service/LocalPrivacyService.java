package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.config.SyntheticErasurePolicy;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.security.OwnerScope;
import org.bson.types.ObjectId;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.LocalPrivacySerialGate;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class LocalPrivacyService {
    private static final Logger LOG=LoggerFactory.getLogger(LocalPrivacyService.class);
    static final List<String> OWNED=List.of("student_profiles","resumes","resume_analysis","resume_refinements","ats_analysis","skill_gap_analysis","roadmaps","local_roadmap_completions","career_insights","projects","applications","interview_sessions","account_tokens");
    // Deliberate per-collection field allowlist; never serialize raw legacy objects, credentials, PDF bytes, tokens or provider payloads.
    static final Map<String,List<String>> FIELDS=Map.ofEntries(
        Map.entry("users",List.of("email","fullName","college","branch","graduationYear","targetRole","skills","interests","githubUrl","linkedinUrl","portfolioUrl","currentYear","targetDomain","dreamCompany","isEmailVerified","createdAt","updatedAt")),
        Map.entry("student_profiles",List.of("email","fullName","phoneNumber","collegeName","studentId","degree","branch","currentYear","graduationYear","dreamRole","skills","interests","weeklyHours","exploring","nextGoal")),
        Map.entry("resumes",List.of("uploadedAt","resumeText")),
        Map.entry("resume_analysis",List.of("resumeScore","atsScore","executiveSummary","overallVerdict","topStrengths","resumeGaps","keyInsights","analyzedAt")),
        Map.entry("resume_refinements",List.of("companyName","jobDescription","customPrompt","summary","refinedResume","createdAt")),
        Map.entry("ats_analysis",List.of("atsScore","detectedKeywords","missingKeywords","missingSections","atsRisks","quickWins","analyzedAt")),
        Map.entry("skill_gap_analysis",List.of("targetRole","currentSkills","skillMatchPercentage","readinessScore","missingSkills","prioritySkills","recommendedProjects","generatedAt")),
        Map.entry("roadmaps",List.of("email")), // legacy raw generated JSON omitted
        Map.entry("local_roadmap_completions",List.of("targetRole","milestoneId")),
        Map.entry("career_insights",List.of("createdAt")), // intentionally omit legacy raw generated JSON
        Map.entry("projects",List.of("projectName","description","techStack","githubUrl","liveUrl","portfolioStatus","createdAt","updatedAt")),
        Map.entry("applications",List.of("company","role","status","applicationDate","notes","listingUrl","listingId","savedDate","updatedDate")),
        Map.entry("interview_sessions",List.of("company","role","interviewType","questionCount","createdAt","endedAt","finalScore","finalRecommendation","finalStrengths","finalImprovements"))
    );
    private final MongoTemplate mongo;
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final boolean enabled;
    public LocalPrivacyService(MongoTemplate mongo,UserRepository users,PasswordEncoder passwords,@Value("${careeros.privacy.single-instance-erase:false}") boolean enabled){
        this.mongo=mongo;this.users=users;this.passwords=passwords;this.enabled=enabled;
    }
    private static Query own(String email){return Query.query(Criteria.where("email").is(email));}
    public Map<String,Object> export(String email){
        var owner=OwnerScope.require(email);
        Map<String,Object> result=new LinkedHashMap<>();
        long outputChars=0;
        // Confirm this exact user incarnation before reading any child collection.
        List<Map.Entry<String,List<String>>> entries=new ArrayList<>(FIELDS.entrySet());
        entries.sort(Comparator.comparingInt(e->"users".equals(e.getKey())?0:1));
        for(var entry:entries){
            boolean account="users".equals(entry.getKey());
            Object storedId=ObjectId.isValid(owner.accountId())?new ObjectId(owner.accountId()):owner.accountId();
            Query q=Query.query(account?Criteria.where("_id").is(storedId).and("email").is(owner.email()):OwnedStudentRecords.criteria(owner)).limit(501);
            q.fields().include("email");entry.getValue().forEach(q.fields()::include);
            if(account)q.fields().include("_id").include("authVersion").include("isActive").include("ownershipSchema");
            else q.fields().exclude("_id").include("ownerAccountId");
            List<Map<String,Object>> sanitized=new ArrayList<>();
            q.cursorBatchSize(5);
            try(var rows=mongo.stream(q,Document.class,entry.getKey())){
                var iterator=rows.iterator();
                while(iterator.hasNext()){
                    if(sanitized.size()>=500)throw tooLarge();
                    Document row=iterator.next();
                    // Never expose owner IDs or security metadata; verify scope before projection.
                    if(!owner.email().equals(row.get("email"))||!(account?accountRow(owner,row):childRow(owner,row)))
                        throw new ResponseStatusException(HttpStatus.CONFLICT,"Private export ownership could not be confirmed");
                    Map<String,Object> safe=new LinkedHashMap<>();
                    for(String field:entry.getValue()){
                        Object v=row.get(field);
                        if(v instanceof String || v instanceof Number || v instanceof Boolean || v instanceof Date) safe.put(field,v);
                        else if(v instanceof List<?> list && list.stream().allMatch(x->x instanceof String || x instanceof Number || x instanceof Boolean))safe.put(field,list);
                    }
                    outputChars+=safe.toString().length()+512L;
                    if(outputChars>1_000_000)throw tooLarge();
                    sanitized.add(safe);
                }
            }
            if(account&&sanitized.size()!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,"Verified account no longer available");
            result.put(entry.getKey(),sanitized);
        }
        result.put("scope","Selected active-database account/profile/record fields for this account incarnation, including unbound legacy fields only for preexisting-account compatibility. Private PDF is separately downloadable. Legacy nested/raw provider payloads, other-owner records, credentials, tokens, security metadata, shared caches, and backup/provider copies are omitted. Not a complete operator backup or historical vendor data statement.");
        return result;
    }
    private static boolean accountRow(OwnerScope.Identity owner,Document row){
        Object id=row.get("_id"),version=row.get("authVersion"),schema=row.get("ownershipSchema");
        return id!=null&&owner.accountId().equals(id.toString())&&Boolean.TRUE.equals(row.get("isActive"))
            &&(version==null?owner.authVersion()==0:version instanceof Number n&&n.longValue()==owner.authVersion())
            &&(owner.legacyUnboundAllowed()?schema==null:schema instanceof Number n&&n.intValue()==OwnerScope.CURRENT_SCHEMA);
    }
    private static boolean childRow(OwnerScope.Identity owner,Document row){
        Object id=row.get("ownerAccountId");
        return (id==null||id instanceof String)&&owner.canAccess((String)id);
    }
    private static ResponseStatusException tooLarge(){return new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,"Export exceeds local limit.");}
    public boolean erase(String email,String password,String confirmation){
        if(!enabled||!SyntheticErasurePolicy.fixtureEmail(email))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Account erasure is available only in a disposable synthetic validation environment.");
        if(!"DELETE MY ACCOUNT".equals(confirmation)||password==null||password.getBytes(StandardCharsets.UTF_8).length>72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Confirm deletion and current password.");
        LocalPrivacySerialGate.LOCK.lock();
        try{
            var owner=OwnerScope.require(email);
            User user=users.findById(owner.accountId()).filter(owner::matches).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED));
            if(!Boolean.TRUE.equals(user.getIsActive())||user.getId()==null||user.getPassword()==null||!passwords.matches(password,user.getPassword()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Confirm deletion and current password.");
            long version=AccountCredentialStore.version(user);
            Criteria oldVersion=version==0?new Criteria().orOperator(Criteria.where("authVersion").is(0L),Criteria.where("authVersion").is(null)):Criteria.where("authVersion").is(version);
            Query mark=Query.query(new Criteria().andOperator(Criteria.where("_id").is(user.getId()),Criteria.where("email").is(email),Criteria.where("isActive").is(true),oldVersion));
            if(mongo.updateFirst(mark,new Update().set("isActive",false).set("authVersion",version+1).set("deletionPending",true),User.class).getModifiedCount()!=1)
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Account changed. Sign in again.");
            return complete(email,user.getId());
        }finally{LocalPrivacySerialGate.LOCK.unlock();}
    }
    /** Return false on a retryable failure. Do not log the email, query, personal payload or exception. */
    boolean complete(String email,String id){
        if(!enabled||!SyntheticErasurePolicy.fixtureEmail(email)||id==null||id.isBlank())return false;
        LocalPrivacySerialGate.LOCK.lock();
        try{
            Query pending=Query.query(Criteria.where("_id").is(id).and("email").is(email).and("isActive").is(false).and("deletionPending").is(true));
            if(!mongo.exists(pending,User.class))return false;
            for(String collection:OWNED)mongo.remove(own(email),collection);
            for(String collection:OWNED)if(mongo.count(own(email),collection)!=0)return false;
            return mongo.remove(pending,User.class).getDeletedCount()==1;
        }catch(RuntimeException ex){return false;}finally{LocalPrivacySerialGate.LOCK.unlock();}
    }
    @Scheduled(fixedDelay=60000,initialDelay=60000)
    public void retryPending(){
        if(!enabled)return;
        LocalPrivacySerialGate.LOCK.lock();
        try{
            int failed=0;
            for(User user:mongo.find(Query.query(Criteria.where("deletionPending").is(true).and("isActive").is(false)).limit(20),User.class)){
                if(user.getId()==null||user.getEmail()==null||!complete(user.getEmail(),user.getId()))failed++;
            }
            // Aggregate-only operator signal; never log account identifiers, query or exception.
            if(failed>0)LOG.warn("Local account erasure retry batch has {} unresolved records",failed);
        }catch(RuntimeException ignored){LOG.warn("Local account erasure retry batch could not be checked");}finally{LocalPrivacySerialGate.LOCK.unlock();}
    }
}

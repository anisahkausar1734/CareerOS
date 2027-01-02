package com.careeros.careeros_backend.config;

import com.careeros.careeros_backend.security.AuthDigests;
import com.careeros.careeros_backend.service.HostedBetaMailLedger;
import com.mongodb.client.model.CountOptions;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.data.mongodb.core.MongoTemplate;
import java.time.*;import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.AtomicBoolean;

/** Full invite API remains closed until actual startup metadata/ledger checks succeed. */
public final class FullInviteStartupReadiness {
    private final AtomicBoolean ready=new AtomicBoolean(false);
    public boolean ready(){return ready.get();}
    void markReady(){ready.set(true);}
    @Configuration(proxyBeanMethods=false)
    @ConditionalOnProperty(name="careeros.full-invite.enabled",havingValue="true")
    static class Preflight {
        private static final Map<String,Integer> COUNTS=Map.ofEntries(Map.entry("users",5),Map.entry("student_profiles",5),Map.entry("resumes",5),Map.entry("resume_portfolio",15),Map.entry("resume_builder_drafts",5),Map.entry("skill_gap_analysis",5),Map.entry("local_roadmap_completions",1250),Map.entry("projects",250),Map.entry("applications",500),Map.entry("beta_owned_creation_limits",10),Map.entry("interview_practice_sessions",60),Map.entry("career_guided_plans",5),Map.entry("career_progress_snapshots",5),Map.entry("career_explorer_saved",5),Map.entry("professional_records",5),Map.entry("help_feedback_logs",5),Map.entry("career_notification_state",5),Map.entry("account_tokens",200),Map.entry("beta_invitation_claims",5),Map.entry("auth_rate_windows",5000),Map.entry("learning_resources",5000),Map.entry("learning_videos",5000),Map.entry("project_blueprints",1000),Map.entry("career_ai_copilot_results",50),Map.entry("career_ai_quota",1),Map.entry("github_evidence_request_budget",1000),Map.entry("jsearch_request_budget",401));
        private static final Set<String> EMPTY=Set.of("resume_analysis","resume_refinements","ats_analysis","roadmaps","career_insights","interview_sessions","career_ai_conversations","repository_evidence","repository_evidence_cache");
        @Bean ApplicationRunner fullInviteVerify(MongoTemplate mongo,Environment env,HostedBetaMailLedger ledger,FullInviteStartupReadiness barrier){return args->{
            try{
                HostedBetaPolicy p=HostedBetaPolicy.from(env);if(!p.full()||!p.active())throw invalid();
                var missing=DatabaseIndexReadiness.missing(name->mongo.getCollection(name).listIndexes().maxTime(5,TimeUnit.SECONDS).into(new ArrayList<>()));if(!missing.isEmpty())throw invalid();
                var names=mongo.getCollectionNames();if(names.size()>128)throw invalid();
                for(String name:names){Integer cap=COUNTS.get(name);if(cap==null&&!EMPTY.contains(name))throw invalid();long n=mongo.getCollection(name).countDocuments(new Document(),new CountOptions().limit(cap==null?1:cap+1));if(n>(cap==null?0:cap))throw invalid();}
                Document projection=new Document("_id",1).append("email",1).append("role",1).append("ownershipSchema",1).append("betaPrivacyVersion",1).append("betaAdultAcceptedAt",1).append("betaConsentAt",1).append("betaSignupAttestedAt",1).append("isEmailVerified",1).append("isActive",1).append("deletionPending",1);
                for(Document user:mongo.getCollection("users").find().projection(projection).limit(6)){
                    Object email=user.get("email"),at=user.get("betaConsentAt"),adult=user.get("betaAdultAcceptedAt"),schema=user.get("ownershipSchema");
                    if(!(user.get("_id") instanceof ObjectId)||!(email instanceof String address)||!p.permitsAddress(address)||!"STUDENT".equals(user.get("role"))||!(schema instanceof Integer||schema instanceof Long)||((Number)schema).longValue()!=1||!p.privacyVersion().equals(user.get("betaPrivacyVersion"))||!consentState(p,user,at,adult)||!(user.get("isActive") instanceof Boolean active)||!(user.get("deletionPending") instanceof Boolean pending)||active==pending)throw invalid();
                }
                Instant now=Instant.now();verifyMail(mongo,ledger,"mail-brevo-global-period",2592000L,200L,now);
                for(Instant day=now;day.plusSeconds(70).isBefore(p.expiresAt());day=Instant.ofEpochSecond(Math.floorDiv(day.getEpochSecond(),86400L)*86400L+86400L))verifyMail(mongo,ledger,"mail-brevo-global-daily",86400L,20L,day);
                barrier.markReady();java.util.logging.Logger.getLogger(FullInviteStartupReadiness.class.getName()).info("CAREEROS_FULL_INVITE_PREFLIGHT_OK: index, collection, account and mail ledger scopes observed");
            }catch(RuntimeException e){throw invalid();}
        };}
        private static boolean consentState(HostedBetaPolicy p,Document user,Object at,Object adult){
            if(!p.emailAllowlistedSignup())return at instanceof Date date&&Objects.equals(adult,at)&&p.withinCohort(date.toInstant());
            Object provisional=user.get("betaSignupAttestedAt");
            if(!(provisional instanceof Date signup)||!p.withinCohort(signup.toInstant()))return false;
            if(Boolean.FALSE.equals(user.get("isEmailVerified")))return at==null&&adult==null;
            return Boolean.TRUE.equals(user.get("isEmailVerified"))&&at instanceof Date date&&Objects.equals(adult,at)&&p.withinCohort(date.toInstant())&&!date.before(signup);
        }
        private static void verifyMail(MongoTemplate mongo,HostedBetaMailLedger ledger,String key,long seconds,long limit,Instant now){long start=Math.floorDiv(now.getEpochSecond(),seconds)*seconds;String id=AuthDigests.sha256(key+"|"+start+"|"+seconds);ledger.requireMail(mongo.getCollection("auth_rate_windows").find(new Document("_id",id)).first(),key,id,limit,seconds,now);}
        private static IllegalStateException invalid(){return new IllegalStateException("CAREEROS_FULL_INVITE_PREFLIGHT_FAILED: required database and mail ledger scope unavailable");}
    }
}

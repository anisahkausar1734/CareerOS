package com.careeros.careeros_backend.service;

import java.time.*;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** Local or explicitly isolated hosted-smoke operator verification. This is not a provider account
 * lookup or billing guarantee: stale/unknown/missing attestations fail closed. */
@Component
public class CentralAiPolicy {
    static final String PROVIDER="GroqCloud",MODEL="openai/gpt-oss-20b";
    // Full outgoing JSON bytes plus conservative LOCAL template/tokenization
    // margin. Groq does not publish a hard hosted-template overhead bound.
    static final int MAX_WIRE_BYTES=4096,LOCAL_TEMPLATE_MARGIN=2048,
        INPUT_RESERVE=MAX_WIRE_BYTES+LOCAL_TEMPLATE_MARGIN,OUTPUT_RESERVE=1024,
        MAX_COMPLETION=OUTPUT_RESERVE,MINUTE_RESERVE=INPUT_RESERVE+OUTPUT_RESERVE,
        CALL_SPACING_SECONDS=90;
    private static final String PREFIX="careeros.ai.";
    private final Environment env;
    private final Clock clock;
    @org.springframework.beans.factory.annotation.Autowired
    public CentralAiPolicy(Environment env){this(env,Clock.systemUTC());}
    CentralAiPolicy(Environment env,Clock clock){this.env=env;this.clock=clock;}
    record Configuration(String model,String key,Instant verifiedAt,Instant unblockReviewedAt,int dailyRequests,int monthlyRequests,int userDailyRequests,
        long dailyTokens,long monthlyTokens,long baselineDailyRequests,long baselineMonthlyRequests,long baselineDailyTokens,long baselineMonthlyTokens){
        @Override public String toString(){return "CentralAiConfiguration[redacted]";}
    }
    public boolean hosted(){return "true".equalsIgnoreCase(env.getProperty("careeros.hosted-pilot.enabled","false"));}
    private Optional<com.careeros.careeros_backend.config.HostedValidationPolicy> hostedSmoke(){
        if(!hosted())return Optional.empty();
        try{var v=com.careeros.careeros_backend.config.HostedPilotPolicy.from(env).validation();
            return v.integration()&&v.active()&&"groq".equals(v.provider())?Optional.of(v):Optional.empty();
        }catch(RuntimeException invalid){return Optional.empty();}
    }
    boolean hostedValidation(){return hostedSmoke().isPresent();}
    boolean hostedValidationFor(String email){return hostedSmoke().filter(v->v.account().equals(email)).isPresent();}
    /** The private deterministic workspace is intentionally distinct from all
     * external provider release decisions. Never use this for AI or provider
     * transport, preview, generation, or hosted synthetic fixtures. */
    private Optional<com.careeros.careeros_backend.config.HostedBetaPolicy> fullInvitePolicy(){
        if(!hosted())return Optional.empty();
        try{var beta=com.careeros.careeros_backend.config.HostedPilotPolicy.from(env).beta();
            return beta.enabled()&&beta.full()&&beta.active()?Optional.of(beta):Optional.empty();
        }catch(RuntimeException invalid){return Optional.empty();}
    }
    boolean fullInvite(){return fullInvitePolicy().isPresent();}
    // Unlike active capability, a configured full profile remains identifiable
    // after expiry or invalidation and must never fall back to closed pilot.
    boolean fullInviteConfigured(){
        try{return env.getProperty("careeros.full-invite.enabled",Boolean.class,false)||
            Arrays.asList(env.getActiveProfiles()).contains("hosted-invite-full")||
            "hosted-invite-full".equals(env.getProperty("careeros.release.mode",""));}
        catch(RuntimeException invalid){return true;}
    }
    boolean fullInviteFor(String email){return fullInvitePolicy().filter(beta->beta.permitsAddress(email)).isPresent();}
    boolean privateWorkspaceRelease(String email){return hosted()?fullInviteFor(email):localRelease();}
    boolean fullInviteOwner(com.careeros.careeros_backend.model.User user){return fullInvitePolicy().filter(beta->beta.permitsFullAccount(user)).isPresent();}
    boolean fullGroq(){return fullInvitePolicy().filter(beta->beta.providerActive("groq")).isPresent();}
    boolean fullGroqFor(String email){return fullInvitePolicy().filter(beta->beta.providerActive("groq")&&beta.permitsAddress(email)).isPresent();}
    boolean availableRelease(){return hostedValidation()||fullGroq()||!hosted()&&localRelease()&&"local".equals(env.getProperty("careeros.release.mode","local"));}
    Optional<Configuration> current(){
        try{
            if(!availableRelease()||!yes("enabled")||!yes("free-account-verified")||
                !yes("no-billing-verified")||!yes("zdr-verified")||!yes("terms-verified")||!yes("dedicated-org-verified")||!yes("window-safety-verified"))return Optional.empty();
            String model=required("model"),key=required("key");
            if(!MODEL.equals(model)||key.length()<12||key.length()>500||key.chars().anyMatch(c->c<33||c>126))return Optional.empty();
            Instant now=clock.instant(),verified=Instant.parse(required("verified-at"));
            if(verified.isAfter(now)||!verified.atOffset(ZoneOffset.UTC).toLocalDate().equals(now.atOffset(ZoneOffset.UTC).toLocalDate())||verified.plus(Duration.ofHours(24)).isBefore(now))return Optional.empty();
            String reviewed=env.getProperty(PREFIX+"unblock-reviewed-at","");
            if(fullGroq()&&!reviewed.isBlank())return Optional.empty();
            Instant unblock=reviewed.isBlank()?null:Instant.parse(reviewed);
            if(unblock!=null&&(unblock.isAfter(now)||verified.isBefore(unblock)))return Optional.empty();
            int daily=(int)number("daily-request-cap",1,10),monthly=(int)number("monthly-request-cap",1,100),user=(int)number("user-daily-request-cap",1,2);
            number("verified-minute-request-cap",1,10000);
            number("verified-minute-token-cap",MINUTE_RESERVE,10_000_000);
            // Combined-only is an explicit operator observation, never an
            // assumption that independent input/output restrictions do not exist.
            String minuteMode=required("verified-minute-token-mode");
            if("split".equals(minuteMode)){
                number("verified-minute-input-cap",INPUT_RESERVE,10_000_000);
                number("verified-minute-output-cap",OUTPUT_RESERVE,10_000_000);
            }else if("combined".equals(minuteMode)){
                if(!env.getProperty(PREFIX+"verified-minute-input-cap","").isBlank()||
                    !env.getProperty(PREFIX+"verified-minute-output-cap","").isBlank())return Optional.empty();
            }else return Optional.empty();
            long dailyTokens=number("daily-token-cap",MINUTE_RESERVE,10_000_000),monthlyTokens=number("monthly-token-cap",MINUTE_RESERVE,100_000_000);
            long dr=number("baseline-daily-requests",0,1_000_000),mr=number("baseline-monthly-requests",0,1_000_000),
                dt=number("baseline-daily-tokens",0,1_000_000_000),mt=number("baseline-monthly-tokens",0,1_000_000_000);
            if(daily>monthly||user>daily||dailyTokens>monthlyTokens||dr>mr||dt>mt)return Optional.empty();
            return Optional.of(new Configuration(model,key,verified,unblock,daily,monthly,user,dailyTokens,monthlyTokens,dr,mr,dt,mt));
        }catch(RuntimeException invalid){return Optional.empty();}
    }
    boolean localRelease(){
        if(!Set.of("127.0.0.1","localhost","::1","[::1]").contains(env.getProperty("server.address","127.0.0.1").toLowerCase(Locale.ROOT)))return false;
        for(String flag:List.of("careeros.mail-validation.enabled","careeros.auth.mail-validation.enabled","careeros.session-validation.enabled","careeros.privacy.single-instance-erase","careeros.production.enabled"))
            if(!"false".equalsIgnoreCase(env.getProperty(flag,"false")))return false;
        for(String profile:env.getActiveProfiles())if(!Set.of("default","local").contains(profile))return false;
        for(String profile:env.getDefaultProfiles())if(!Set.of("default","local").contains(profile))return false;
        return true;
    }
    private boolean yes(String name){return "true".equals(env.getProperty(PREFIX+name));}
    private String required(String name){String value=env.getProperty(PREFIX+name);if(value==null||value.isBlank())throw new IllegalArgumentException();return value;}
    private long number(String name,long min,long max){String raw=required(name);if(!raw.matches("[0-9]{1,12}"))throw new IllegalArgumentException();long value=Long.parseLong(raw);if(value<min||value>max)throw new IllegalArgumentException();return value;}
}

package com.careeros.careeros_backend.config;

import com.careeros.careeros_backend.security.LocalAccountPolicy;
import org.springframework.core.env.Environment;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;

/** Explicitly isolated, adult-only, time-limited feedback beta. Not production.
 * Secrets and the invite list are runtime-only. Attestations are not evidence
 * of provider/account exclusivity or legal clearance. */
public final class HostedBetaPolicy {
    public static final String PRIVACY_VERSION="beta-v1";
    public static final String FULL_PRIVACY_VERSION="full-v1";
    public static final String FULL_DATABASE_PATTERN="/careeros_hosted_full_[a-z0-9_]{3,17}";
    public static final String DATABASE_PATTERN="/careeros_hosted_beta_[a-z0-9_]{3,17}";
    public static final List<String> FEATURES=List.of("profile","skill-gap","roadmap","learning","explorer","copilot","export","withdraw");
    public static final List<String> FULL_FEATURES=List.of("profile","skill-gap","roadmap","learning","explorer","explorer-saved","copilot","copilot-plans","projects","resume-private","resume-builder","resume-refinement","opportunity-manual","applications","application-resume-association","interview-sessions","professional-records","progress-snapshots","notifications","help-feedback","export","withdraw");
    private static final String PREFIX="careeros.beta.";
    private final boolean enabled,full,emailAllowlistedSignup;
    private final Map<String,String> invites;
    private final String contact,sender,key;
    private final Instant startsAt,expiresAt;
    private final Clock clock;
    private final HostedFullProviderPolicy providers;
    private HostedBetaPolicy(boolean enabled,boolean full,boolean emailAllowlistedSignup,Map<String,String> invites,String contact,String sender,String key,Instant startsAt,Instant expiresAt,Clock clock,HostedFullProviderPolicy providers){
        this.enabled=enabled;this.full=full;this.emailAllowlistedSignup=emailAllowlistedSignup;this.invites=Map.copyOf(invites);this.contact=contact;this.sender=sender;this.key=key;this.startsAt=startsAt;this.expiresAt=expiresAt;this.clock=clock;this.providers=providers;
    }
    static HostedBetaPolicy disabled(){return new HostedBetaPolicy(false,false,false,Map.of(),"","","",Instant.EPOCH,Instant.EPOCH,Clock.systemUTC(),HostedFullProviderPolicy.disabled(Clock.systemUTC()));}
    public static HostedBetaPolicy from(Environment env){return from(env,Clock.systemUTC());}
    static HostedBetaPolicy from(Environment env,Clock clock){
        boolean enabled=env.getProperty(PREFIX+"enabled",Boolean.class,false);
        boolean profile=Arrays.asList(env.getActiveProfiles()).contains("hosted-invite-beta");
        boolean full=env.getProperty("careeros.full-invite.enabled",Boolean.class,false), fullProfile=Arrays.asList(env.getActiveProfiles()).contains("hosted-invite-full");
        String signupMode=env.getProperty("careeros.full-invite.email-allowlisted-signup","false");
        if(!Set.of("true","false").contains(signupMode)||("true".equals(signupMode)&&(!full||!fullProfile)))throw invalid();
        boolean emailAllowlistedSignup="true".equals(signupMode);
        if(!enabled&&!profile&&!full&&!fullProfile){if(HostedFullProviderPolicy.anyRequested(env))throw invalid();return disabled();}
        if(enabled==full||enabled!=profile||full!=fullProfile||!Set.copyOf(Arrays.asList(env.getActiveProfiles())).equals(Set.of("hosted-pilot",full?"hosted-invite-full":"hosted-invite-beta"))||
            !env.getProperty("careeros.hosted-pilot.enabled",Boolean.class,false)||
            !(full?"hosted-invite-full":"hosted-invite-beta").equals(env.getProperty("careeros.release.mode",""))||
            !env.getProperty("careeros.hosted-pilot.emails","").isBlank()||
            env.getProperty("careeros.hosted-pilot.synthetic-ack",Boolean.class,false)||
            !env.getProperty("careeros.hosted-validation.mode","").isBlank()||
            env.getProperty("careeros.mail-validation.enabled",Boolean.class,false)||
            (!full&&(env.getProperty("careeros.ai.enabled",Boolean.class,false)||"true".equalsIgnoreCase(env.getProperty("JSEARCH_FREE_PLAN_CONFIRMED","false"))))||
            !env.getProperty("careeros.ops.admission-enabled",Boolean.class,false)||
            !env.getProperty("careeros.ops.preflight-on-start",Boolean.class,false))throw invalid();
        for(String flag:List.of("operator-ack","adults-only-ack","privacy-ops-ack","backup-drill-ack","mail.free-plan-ack","mail.verified-sender-ack","mail.privacy-settings-ack","mail.exclusive-runtime-ack","mail.ledger-handover-ack"))
            if(!"true".equals(env.getProperty(PREFIX+flag)))throw invalid();
        if(full)for(String flag:List.of("privacy-review-ack","full-data-drill-ack","deterministic-features-ack","hosted-email-drill-ack","operator-retention-ack"))
            if(!"true".equals(env.getProperty("careeros.full-invite."+flag)))throw invalid();
        String contact=env.getProperty(PREFIX+"contact","");
        String sender=env.getProperty(PREFIX+"mail.sender","");
        String key=env.getProperty(PREFIX+"mail.api-key","");
        if(!actual(contact)||!actual(sender)||key.isBlank()||key.length()>500||key.chars().anyMatch(c->c<33||c>126))throw invalid();
        Map<String,String> invites=new LinkedHashMap<>();
        Set<String> digests=new HashSet<>();
        for(String raw:env.getProperty(PREFIX+"invites","").split(",",-1)){
            int split=raw.indexOf('=');
            if(split<1)throw invalid();
            String email=raw.substring(0,split).strip(),digest=raw.substring(split+1).strip();
            if(!actual(email)||!digest.matches("[0-9a-f]{64}")||digest.matches("([0-9a-f])\\1{63}")||
                invites.putIfAbsent(email,digest)!=null||!digests.add(digest))throw invalid();
        }
        if(invites.isEmpty()||invites.size()>5)throw invalid();
        Instant now=clock.instant(),start,end;
        try{start=Instant.parse(env.getProperty(PREFIX+"starts-at",""));end=Instant.parse(env.getProperty(PREFIX+"expires-at",""));}catch(RuntimeException malformed){throw invalid();}
        if(start.isAfter(now)||!end.isAfter(now)||!end.isAfter(start)||end.isAfter(start.plus(Duration.ofHours(72)))||
            Math.floorDiv(start.getEpochSecond(),2592000)!=Math.floorDiv(end.minusNanos(1).getEpochSecond(),2592000))throw invalid();
        var providers=HostedFullProviderPolicy.from(env,full,start,end,clock);
        return new HostedBetaPolicy(true,full,emailAllowlistedSignup,invites,contact,sender,key,start,end,clock,providers);
    }
    private static IllegalStateException invalid(){return new IllegalStateException("Invite-only beta prerequisites missing, expired or invalid");}
    private static boolean actual(String email){return email.equals(email.toLowerCase(Locale.ROOT))&&MailValidationPolicy.actualEmail(email)&&!LocalAccountPolicy.isReserved(email);}
    public boolean enabled(){return enabled;}
    public boolean full(){return enabled&&full;}
    public boolean emailAllowlistedSignup(){return full()&&emailAllowlistedSignup;}
    public boolean withinCohort(Instant value){return value!=null&&!value.isBefore(startsAt)&&value.isBefore(expiresAt)&&!value.isAfter(clock.instant());}
    public String databasePattern(){return full()?FULL_DATABASE_PATTERN:DATABASE_PATTERN;}
    public List<String> features(){if(!full())return FEATURES;var result=new ArrayList<>(FULL_FEATURES);if(providerHistoryAvailable())result.add("provider-groq-history");for(String name:List.of("github","jsearch","groq"))if(providerActive(name))result.add("provider-"+name);return List.copyOf(result);}
    public boolean permitsFullAccount(com.careeros.careeros_backend.model.User user){return full()&&user!=null&&permitsAddress(user.getEmail())&&Boolean.TRUE.equals(user.getIsActive())&&Boolean.TRUE.equals(user.getIsEmailVerified())&&!Boolean.TRUE.equals(user.getDeletionPending())&&"STUDENT".equals(user.getRole())&&Integer.valueOf(1).equals(user.getOwnershipSchema())&&privacyVersion().equals(user.getBetaPrivacyVersion())&&(!emailAllowlistedSignup()||withinCohort(user.getBetaSignupAttestedAt())&&user.getBetaConsentAt()!=null&&!user.getBetaConsentAt().isBefore(user.getBetaSignupAttestedAt()))&&user.getBetaConsentAt()!=null&&user.getBetaConsentAt().equals(user.getBetaAdultAcceptedAt())&&!user.getBetaConsentAt().isBefore(startsAt)&&user.getBetaConsentAt().isBefore(expiresAt)&&!user.getBetaConsentAt().isAfter(clock.instant());}
    public boolean providerHistoryAvailable(){return full()&&HostedFullProviderPolicy.supported("groq");}
    public boolean providerConfigured(String name){return full()&&providers.configured(name);}
    public boolean providerActive(String name){return full()&&active()&&providers.active(name);}
    public Instant providerExpiresAt(String name){return providers.expiresAt(name);}
    public boolean active(){Instant now=clock.instant();return enabled&&!now.isBefore(startsAt)&&now.isBefore(expiresAt);}
    public Instant startsAt(){return startsAt;}
    public Instant expiresAt(){return expiresAt;}
    public Set<String> recipients(){return invites.keySet();}
    public String contact(){return contact;}
    public String sender(){return sender;}
    public String apiKey(){return key;}
    public String privacyVersion(){return full()?FULL_PRIVACY_VERSION:PRIVACY_VERSION;}
    public String inviteDigest(String normalizedEmail){return normalizedEmail==null?null:invites.get(normalizedEmail);}
    public boolean permitsAddress(String normalizedEmail){return active()&&normalizedEmail!=null&&invites.containsKey(normalizedEmail);}
    public boolean acceptsInvite(String email,String token){
        String expected=inviteDigest(email);
        if(!active()||expected==null||token==null||!token.matches("[0-9a-f]{64}"))return false;
        try{return MessageDigest.isEqual(HexFormat.of().parseHex(expected),MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)));}
        catch(Exception impossible){return false;}
    }
    @Override public String toString(){return "HostedBetaPolicy[redacted]";}
}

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
    public static final String DATABASE_PATTERN="/careeros_hosted_beta_[a-z0-9_]{3,17}";
    public static final List<String> FEATURES=List.of("profile","skill-gap","roadmap","learning","explorer","copilot","export","withdraw");
    private static final String PREFIX="careeros.beta.";
    private final boolean enabled;
    private final Map<String,String> invites;
    private final String contact,sender,key;
    private final Instant startsAt,expiresAt;
    private final Clock clock;
    private HostedBetaPolicy(boolean enabled,Map<String,String> invites,String contact,String sender,String key,Instant startsAt,Instant expiresAt,Clock clock){
        this.enabled=enabled;this.invites=Map.copyOf(invites);this.contact=contact;this.sender=sender;this.key=key;this.startsAt=startsAt;this.expiresAt=expiresAt;this.clock=clock;
    }
    static HostedBetaPolicy disabled(){return new HostedBetaPolicy(false,Map.of(),"","","",Instant.EPOCH,Instant.EPOCH,Clock.systemUTC());}
    public static HostedBetaPolicy from(Environment env){return from(env,Clock.systemUTC());}
    static HostedBetaPolicy from(Environment env,Clock clock){
        boolean enabled=env.getProperty(PREFIX+"enabled",Boolean.class,false);
        boolean profile=Arrays.asList(env.getActiveProfiles()).contains("hosted-invite-beta");
        if(!enabled&&!profile)return disabled();
        if(!enabled||!profile||!Set.copyOf(Arrays.asList(env.getActiveProfiles())).equals(Set.of("hosted-pilot","hosted-invite-beta"))||
            !env.getProperty("careeros.hosted-pilot.enabled",Boolean.class,false)||
            !"hosted-invite-beta".equals(env.getProperty("careeros.release.mode",""))||
            !env.getProperty("careeros.hosted-pilot.emails","").isBlank()||
            env.getProperty("careeros.hosted-pilot.synthetic-ack",Boolean.class,false)||
            !env.getProperty("careeros.hosted-validation.mode","").isBlank()||
            env.getProperty("careeros.mail-validation.enabled",Boolean.class,false)||
            env.getProperty("careeros.ai.enabled",Boolean.class,false)||
            "true".equalsIgnoreCase(env.getProperty("JSEARCH_FREE_PLAN_CONFIRMED","false"))||
            !env.getProperty("careeros.ops.admission-enabled",Boolean.class,false)||
            !env.getProperty("careeros.ops.preflight-on-start",Boolean.class,false))throw invalid();
        for(String flag:List.of("operator-ack","adults-only-ack","privacy-ops-ack","backup-drill-ack","mail.free-plan-ack","mail.verified-sender-ack","mail.privacy-settings-ack","mail.exclusive-runtime-ack","mail.ledger-handover-ack"))
            if(!"true".equals(env.getProperty(PREFIX+flag)))throw invalid();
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
        return new HostedBetaPolicy(true,invites,contact,sender,key,start,end,clock);
    }
    private static IllegalStateException invalid(){return new IllegalStateException("Invite-only beta prerequisites missing, expired or invalid");}
    private static boolean actual(String email){return email.equals(email.toLowerCase(Locale.ROOT))&&MailValidationPolicy.actualEmail(email)&&!LocalAccountPolicy.isReserved(email);}
    public boolean enabled(){return enabled;}
    public boolean active(){Instant now=clock.instant();return enabled&&!now.isBefore(startsAt)&&now.isBefore(expiresAt);}
    public Instant startsAt(){return startsAt;}
    public Instant expiresAt(){return expiresAt;}
    public Set<String> recipients(){return invites.keySet();}
    public String contact(){return contact;}
    public String sender(){return sender;}
    public String apiKey(){return key;}
    public String privacyVersion(){return PRIVACY_VERSION;}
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

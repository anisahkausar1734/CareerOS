package com.careeros.careeros_backend.config;

import com.careeros.careeros_backend.security.LocalAccountPolicy;
import org.springframework.core.env.Environment;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Temporary, explicitly operator-controlled smoke tests, NOT a public release.
 * All access tokens are high-entropy, non-ambient header credentials; only their
 * SHA-256 digest is configured server-side. No session or client persistence. */
public final class HostedValidationPolicy {
    public static final String HEADER="X-CareerOS-Validation-Access";
    public static final String QUESTION="A fictional third-year CSE student knows basic Python. What three steps should they take to prepare for a backend internship?";
    public static final String REPOSITORY="https://github.com/gabrielecirulli/2048";
    private static final String PREFIX="careeros.hosted-validation.";
    private final String mode,provider,account,accessDigest;
    private final Instant expiresAt;
    private final Clock clock;
    private HostedValidationPolicy(String mode,String provider,String account,String accessDigest,Instant expiresAt,Clock clock){
        this.mode=mode;this.provider=provider;this.account=account;this.accessDigest=accessDigest;this.expiresAt=expiresAt;this.clock=clock;
    }
    static HostedValidationPolicy disabled(){return new HostedValidationPolicy("","","","",Instant.EPOCH,Clock.systemUTC());}
    public String mode(){return mode;}
    public String provider(){return provider;}
    public String account(){return account;}
    public Instant expiresAt(){return expiresAt;}
    public boolean enabled(){return !mode.isEmpty();}
    public boolean integration(){return "integration".equals(mode);}
    public boolean mail(){return "mail".equals(mode);}
    public boolean active(){return enabled()&&clock.instant().isBefore(expiresAt);}
    @Override public String toString(){return "HostedValidationPolicy[redacted]";}
    public boolean accepts(String token){
        if(!active()||token==null||!token.matches("[0-9a-f]{64}"))return false;
        try {
            byte[] actual=MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
            return MessageDigest.isEqual(HexFormat.of().parseHex(accessDigest),actual);
        } catch(Exception impossible){return false;}
    }
    static boolean profile(Environment env,String name){return Arrays.asList(env.getActiveProfiles()).contains(name);}
    private static IllegalStateException invalid(){return new IllegalStateException("Temporary hosted validation prerequisites missing, expired or invalid");}
    private static boolean yes(Environment env,String name){return "true".equals(env.getProperty(PREFIX+name));}
    public static HostedValidationPolicy from(Environment env){return from(env,Clock.systemUTC());}
    static HostedValidationPolicy from(Environment env,Clock clock){
        String mode=env.getProperty(PREFIX+"mode","");
        boolean integrationProfile=profile(env,"hosted-integration-validation"),mailProfile=profile(env,"hosted-mail-validation");
        if(mode.isEmpty()&&!integrationProfile&&!mailProfile)return disabled();
        boolean integration="integration".equals(mode),mail="mail".equals(mode);
        if(!integration&&!mail||integration!=integrationProfile||mail!=mailProfile||
            !Set.copyOf(Arrays.asList(env.getActiveProfiles())).equals(Set.of("hosted-pilot",integration?"hosted-integration-validation":"hosted-mail-validation"))||
            !env.getProperty("careeros.hosted-pilot.enabled",Boolean.class,false)||
            !yes(env,"operator-ack")||!yes(env,"exclusive-runtime-ack")||!yes(env,"ledger-handover-ack")||
            !env.getProperty("careeros.ops.admission-enabled",Boolean.class,false)||
            !env.getProperty("careeros.release.mode","").equals(integration?"hosted-integration-validation":"hosted-mail-validation"))throw invalid();
        String provider=env.getProperty(PREFIX+"provider","");
        if(integration&&!Set.of("jsearch","github","groq").contains(provider)||mail&&!"mail".equals(provider))throw invalid();
        if(mail!=env.getProperty("careeros.mail-validation.enabled",Boolean.class,false))throw invalid();
        // Other paid/provider paths stay off even when mistakenly configured.
        if(!"groq".equals(provider)&&env.getProperty("careeros.ai.enabled",Boolean.class,false))throw invalid();
        if(!"jsearch".equals(provider)&&"true".equalsIgnoreCase(env.getProperty("JSEARCH_FREE_PLAN_CONFIRMED","false")))throw invalid();
        String account=env.getProperty("careeros.hosted-pilot.emails","").strip();
        if(!account.equals(account.toLowerCase(Locale.ROOT))||account.length()>254||
            !account.matches("^[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,63}$")||
            (integration?!LocalAccountPolicy.isReserved(account):!MailValidationPolicy.actualEmail(account)))throw invalid();
        if(mail&&!account.equals(env.getProperty("careeros.mail-validation.recipients","").strip()))throw invalid();
        String digest=env.getProperty(PREFIX+"access-sha256","");
        if(!digest.matches("[0-9a-f]{64}")||digest.matches("([0-9a-f])\\1{63}"))throw invalid();
        Instant now=clock.instant(),expiry;
        try{expiry=Instant.parse(env.getProperty(PREFIX+"expires-at",""));}catch(RuntimeException malformed){throw invalid();}
        // Stay inside the existing GitHub UTC-hour and day/month budget windows.
        // Provider ledger guards also require time to finish before expiry.
        if(!expiry.isAfter(now)||!expiry.minusNanos(1).truncatedTo(ChronoUnit.HOURS).equals(now.truncatedTo(ChronoUnit.HOURS)))throw invalid();
        return new HostedValidationPolicy(mode,provider,account,digest,expiry,clock);
    }
}

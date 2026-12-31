package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.config.HostedBetaPolicy;
import java.time.*;
import java.util.Date;
import java.util.function.BooleanSupplier;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Exclusive invite-beta mail quota handover. Every mail bucket (including
 * future UTC days during the short run) is explicitly preseeded from a
 * verified handover; the application never recreates a deleted bucket.
 * No receiver details or provider credentials are stored in these rows.
 */
@Component
public class HostedBetaMailLedger {
    private static final String PREFIX="careeros.beta.ledger.";
    private static final long DAY_SECONDS=86400,PERIOD_SECONDS=2592000;
    private final boolean enabled;
    private final BooleanSupplier active;
    private final Instant startsAt,expiresAt,periodStart;
    private final long initialDaily,period,maxAdditional;

    @Autowired
    public HostedBetaMailLedger(Environment env){
        this(env,HostedBetaPolicy.from(env),Instant.now());
    }
    HostedBetaMailLedger(Environment env,HostedBetaPolicy policy,Instant now){
        this(env,policy.enabled(),policy::active,policy.startsAt(),policy.expiresAt(),now);
    }
    HostedBetaMailLedger(Environment env,boolean enabled,BooleanSupplier active,Instant expectedStartsAt,Instant expiresAt,Instant now){
        this.enabled=enabled;this.active=active;this.expiresAt=expiresAt;
        if(!enabled){startsAt=periodStart=null;initialDaily=period=maxAdditional=0;return;}
        try{
            startsAt=Instant.parse(required(env,"starts-at"));
            periodStart=Instant.parse(required(env,"period-start"));
            if(!startsAt.equals(expectedStartsAt)||startsAt.isAfter(now)||!expiresAt.isAfter(now)||!expiresAt.isAfter(startsAt)||
                expiresAt.isAfter(startsAt.plus(Duration.ofHours(72)))||
                !periodStart.equals(bucketStart(startsAt,PERIOD_SECONDS))||
                !periodStart.equals(bucketStart(now,PERIOD_SECONDS))||
                !periodStart.equals(bucketStart(expiresAt.minusNanos(1),PERIOD_SECONDS)))throw invalid();
            initialDaily=number(env,"daily-count",20);period=number(env,"period-count",200);
            maxAdditional=number(env,"max-additional-attempts",20);
            if(initialDaily>period||maxAdditional<1)throw invalid();
        }catch(RuntimeException malformed){throw invalid();}
    }
    public boolean enabled(){return enabled;}
    private static LocalDate utcDay(Instant value){return value.atOffset(ZoneOffset.UTC).toLocalDate();}
    private static Instant bucketStart(Instant value,long length){return Instant.ofEpochSecond(Math.floorDiv(value.getEpochSecond(),length)*length);}
    private static String required(Environment env,String suffix){
        String value=env.getProperty(PREFIX+suffix);if(value==null||value.isBlank())throw invalid();return value;
    }
    private static long number(Environment env,String suffix,long max){
        String value=required(env,suffix);if(!value.matches("[0-9]{1,3}"))throw invalid();
        long n=Long.parseLong(value);if(n>max)throw invalid();return n;
    }
    private static IllegalStateException invalid(){return new IllegalStateException("Invite beta mail quota handover configuration is unavailable");}
    public static ResponseStatusException unavailable(){return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Invite beta mail capacity is unavailable. No new message was authorized.");}
    public void requireActive(Instant now){
        if(!enabled||!active.getAsBoolean()||now.isBefore(startsAt)||!now.plusSeconds(70).isBefore(expiresAt)||
            !periodStart.equals(bucketStart(now,PERIOD_SECONDS)))throw unavailable();
    }
    private static boolean dayKey(String key){return "mail-brevo-global-daily".equals(key);}
    public long floor(String key,Instant now){
        requireActive(now);
        if(!HostedValidationLedger.mailBudgetKey(key))throw unavailable();
        return dayKey(key)?(utcDay(now).equals(utcDay(startsAt))?initialDaily:0):period;
    }
    public long cap(String key,long configured,Instant now){
        return Math.min(configured,floor(key,now)+maxAdditional);
    }
    public void requireMail(Document row,String key,String id,long limit,long length,Instant now){
        requireActive(now);
        boolean daily=dayKey(key);
        if(!HostedValidationLedger.mailBudgetKey(key)||limit!=(daily?20:200)||length!=(daily?DAY_SECONDS:PERIOD_SECONDS)||
            row==null||!id.equals(row.get("_id"))||!Date.from(bucketStart(now,length).plusSeconds(length+3600)).equals(row.get("expiresAt")))
            throw unavailable();
        Object value=row.get("count");
        if(!(value instanceof Integer||value instanceof Long))throw unavailable();
        long count=((Number)value).longValue();
        if(count<floor(key,now)||count>limit)throw unavailable();
    }
}

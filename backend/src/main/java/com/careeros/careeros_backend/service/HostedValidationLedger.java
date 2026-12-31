package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.config.HostedValidationPolicy;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Temporary hosted validation carries only the already charged quota state,
 * not account data. Independently attested minimums are mandatory, including
 * explicit zeros; each dispatch verifies the copied row and uses existing
 * atomic reservations. No initializer, rollover or unblocking here.
 *
 * Operator must physically stop every other caller and reconcile both ways.
 * An attestation is not proof of external provider/account exclusivity.
 */
@Component
public class HostedValidationLedger {
    private static final String PREFIX="careeros.hosted-validation.ledger.";
    private final boolean hosted,full;
    private final String selectedProvider;
    private final Instant expiresAt;
    private final java.util.function.BooleanSupplier active;
    private final LocalDate day;
    private final Instant hour,periodStart,nextAllowed;
    private final long daily,period,revision,dailyTokens,monthlyTokens,maxAdditional;

    @Autowired
    public HostedValidationLedger(Environment env) {
        this(env,HostedValidationPolicy.from(env),Instant.now());
    }
    HostedValidationLedger(Environment env,HostedValidationPolicy policy,Instant now) {
        this(env,policy.enabled(),policy.provider(),policy.expiresAt(),policy::active,now);
    }
    HostedValidationLedger(Environment env,boolean hosted,String provider,Instant expiresAt,java.util.function.BooleanSupplier active,Instant now) {
        this(env,hosted,provider,expiresAt,active,now,PREFIX,false);
    }
    HostedValidationLedger(Environment env,boolean hosted,String provider,Instant expiresAt,java.util.function.BooleanSupplier active,Instant now,String prefix,boolean full) {
        this.hosted=hosted;this.full=full;this.selectedProvider=provider;this.expiresAt=expiresAt;this.active=active;
        if(!hosted){
            day=null;hour=periodStart=nextAllowed=null;
            daily=period=revision=dailyTokens=monthlyTokens=maxAdditional=0;
            return;
        }
        try{
            day=LocalDate.parse(required(env,prefix,"day"));
            if(!day.equals(utcDay(now))||!day.equals(utcDay(expiresAt.minusNanos(1)))||
                (full&&(!expiresAt.isAfter(now)||!now.truncatedTo(ChronoUnit.HOURS).equals(expiresAt.minusNanos(1).truncatedTo(ChronoUnit.HOURS)))))throw invalid();
            maxAdditional=number(env,prefix,"max-additional-attempts",switch(provider){
                case "jsearch","groq" -> full?5:1; case "github" -> 12; case "mail" -> full?0:4; default -> 0;
            });
            if(maxAdditional<1)throw invalid();
            if("jsearch".equals(provider)){
                daily=number(env,prefix,"daily-count",JSearchBudget.DAILY_CAP);
                period=number(env,prefix,"cycle-count",200);
                if(daily>period)throw invalid();
                hour=periodStart=nextAllowed=null;revision=dailyTokens=monthlyTokens=0;
            }else if("groq".equals(provider)){
                daily=number(env,prefix,"daily-requests",1_000_000);
                period=number(env,prefix,"monthly-requests",1_000_000);
                dailyTokens=number(env,prefix,"daily-tokens",1_000_000_000L);
                monthlyTokens=number(env,prefix,"monthly-tokens",1_000_000_000L);
                revision=number(env,prefix,"revision",999_999_999L);
                nextAllowed=Instant.parse(required(env,prefix,"next-allowed-at"));
                if(daily>period||dailyTokens>monthlyTokens||nextAllowed.getNano()%1_000_000!=0)throw invalid();
                hour=periodStart=null;
            }else if("github".equals(provider)){
                hour=Instant.parse(required(env,prefix,"hour"));
                if(!now.truncatedTo(ChronoUnit.HOURS).equals(hour)||
                    !expiresAt.minusNanos(1).truncatedTo(ChronoUnit.HOURS).equals(hour))throw invalid();
                daily=number(env,prefix,"hour-count",GitHubEvidenceBudget.HOURLY_CAP);
                period=revision=dailyTokens=monthlyTokens=0;periodStart=nextAllowed=null;
            }else if("mail".equals(provider)){
                daily=number(env,prefix,"daily-count",20);
                period=number(env,prefix,"period-count",200);
                periodStart=Instant.parse(required(env,prefix,"period-start"));
                if(!periodStart.equals(bucketStart(now,2592000))||
                    !periodStart.equals(bucketStart(expiresAt.minusNanos(1),2592000))||
                    daily>period)throw invalid();
                hour=nextAllowed=null;revision=dailyTokens=monthlyTokens=0;
            }else throw invalid();
        }catch(RuntimeException malformed){throw invalid();}
    }
    public boolean enabled(){return hosted;}
    private static LocalDate utcDay(Instant value){return value.atOffset(ZoneOffset.UTC).toLocalDate();}
    private static Instant bucketStart(Instant value,long length){return Instant.ofEpochSecond(Math.floorDiv(value.getEpochSecond(),length)*length);}
    private static String required(Environment env,String prefix,String suffix){
        String value=env.getProperty(prefix+suffix);if(value==null||value.isBlank())throw invalid();return value;
    }
    private static long number(Environment env,String prefix,String suffix,long max){
        String value=required(env,prefix,suffix);if(!value.matches("[0-9]{1,12}"))throw invalid();
        long n=Long.parseLong(value);if(n>max)throw invalid();return n;
    }
    private static IllegalStateException invalid(){return new IllegalStateException("Hosted validation quota handover configuration is unavailable");}
    public static ResponseStatusException unavailable(){return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Hosted validation quota handover is unavailable. No new request was authorized.");}
    public void requireProvider(String provider,Instant now){
        if(!enabled()||!active.getAsBoolean()||!provider.equals(selectedProvider)||!day.equals(utcDay(now))||!now.plusSeconds(70).isBefore(expiresAt))throw unavailable();
        if(full&&!now.truncatedTo(ChronoUnit.HOURS).equals(expiresAt.minusNanos(1).truncatedTo(ChronoUnit.HOURS)))throw unavailable();
        if("github".equals(provider)&&!hour.equals(now.truncatedTo(ChronoUnit.HOURS)))throw unavailable();
        if("mail".equals(provider)&&!periodStart.equals(bucketStart(now,2592000)))throw unavailable();
    }
    private static long count(Document row,String field,long floor,long max){
        if(row==null)throw unavailable();
        Object value=row.get(field);
        if(!(value instanceof Integer||value instanceof Long))throw unavailable();
        long n=((Number)value).longValue();if(n<floor||n>max)throw unavailable();return n;
    }
    public long jsearchDailyFloor(){return daily;}
    public long jsearchCycleFloor(){return period;}
    public long jsearchDailyCap(long configured){return Math.min(configured,daily+maxAdditional);}
    public long jsearchCycleCap(long configured){return Math.min(configured,period+maxAdditional);}
    void requireJsearch(Document cycle,Document currentDay,JSearchBudget.Policy config,Instant now){
        requireProvider("jsearch",now);
        if(!config.active(now)||expiresAt.isAfter(config.end())||
            cycle==null||!JSearchBudget.LEDGER.equals(cycle.get("_id"))||
            !Date.from(config.start()).equals(cycle.get("start"))||!Date.from(config.end()).equals(cycle.get("end"))||
            !Boolean.FALSE.equals(cycle.get("blocked"))||cycle.get("pendingId")!=null||cycle.get("pendingAt")!=null||currentDay==null||!day.toString().equals(currentDay.get("_id")))throw unavailable();
        long used=count(cycle,"count",Math.max(period,config.baselineUsed()),200);
        if(count(currentDay,"count",daily,JSearchBudget.DAILY_CAP)>used)throw unavailable();
    }
    void requireGroq(Document row,CentralAiPolicy.Configuration config,Instant now){
        requireProvider("groq",now);
        if(row==null||!CentralAiQuota.ID.equals(row.get("_id"))||!day.toString().equals(row.get("day"))||
            !YearMonth.from(day).toString().equals(row.get("month"))||
            row.get("blockedAt")!=null||row.get("pendingId")!=null||row.get("pendingAt")!=null||
            !(row.get("nextAllowedAt") instanceof Date next)||next.toInstant().isBefore(nextAllowed))throw unavailable();
        count(row,"revision",revision,999_999_999L);
        count(row,"spacingSeconds",CentralAiPolicy.CALL_SPACING_SECONDS,CentralAiPolicy.CALL_SPACING_SECONDS);
        long dr=count(row,"dailyRequests",Math.max(daily,config.baselineDailyRequests()),1_000_000);
        long mr=count(row,"monthlyRequests",Math.max(period,config.baselineMonthlyRequests()),1_000_000);
        long dt=count(row,"dailyTokens",Math.max(dailyTokens,config.baselineDailyTokens()),1_000_000_000L);
        long mt=count(row,"monthlyTokens",Math.max(monthlyTokens,config.baselineMonthlyTokens()),1_000_000_000L);
        if(dr>mr||dt>mt)throw unavailable();
        if(dr>=daily+maxAdditional||mr>=period+maxAdditional||
            dt+CentralAiPolicy.MINUTE_RESERVE>dailyTokens+maxAdditional*CentralAiPolicy.MINUTE_RESERVE||
            mt+CentralAiPolicy.MINUTE_RESERVE>monthlyTokens+maxAdditional*CentralAiPolicy.MINUTE_RESERVE)
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Hosted AI test reservation already used.");
    }
    String githubHourId(){return hour==null?null:hour.toString();}
    long githubFloor(){return daily;}
    long githubCap(){return Math.min(GitHubEvidenceBudget.HOURLY_CAP,daily+maxAdditional);}
    void requireGithub(Document row,Instant now){
        requireProvider("github",now);
        if(row==null||!hour.toString().equals(row.get("_id")))throw unavailable();
        count(row,"count",daily,GitHubEvidenceBudget.HOURLY_CAP);
        if(full&&!(row.get("blocked") instanceof Boolean))throw unavailable();
        if(row.containsKey("blocked")&&!(row.get("blocked") instanceof Boolean))throw unavailable();
        if(row.get("pendingId")!=null||row.get("pendingAt")!=null)throw unavailable();
        if(Boolean.TRUE.equals(row.get("blocked")))throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"GitHub provider restriction persists for this quota window.");
    }
    /** Only the two exact external mail budget keys are subject to handover.
     * Account authentication rate windows still retain their independent caps. */
    public static boolean mailBudgetKey(String key){return "mail-brevo-global-daily".equals(key)||"mail-brevo-global-period".equals(key);}
    public long mailFloor(String key){return "mail-brevo-global-daily".equals(key)?daily:period;}
    public long mailCap(String key,long configured){return Math.min(configured,mailFloor(key)+maxAdditional);}
    public void requireMail(Document row,String key,String id,long limit,long length,Instant now){
        requireProvider("mail",now);
        boolean dayKey="mail-brevo-global-daily".equals(key);
        if(!mailBudgetKey(key)||limit!=(dayKey?20:200)||length!=(dayKey?86400:2592000)||
            row==null||!id.equals(row.get("_id"))||!Date.from(bucketStart(now,length).plusSeconds(length+3600)).equals(row.get("expiresAt")))
            throw unavailable();
        count(row,"count",mailFloor(key),limit);
    }
}

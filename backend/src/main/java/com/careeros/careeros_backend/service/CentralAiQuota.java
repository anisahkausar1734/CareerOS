package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.security.AuthRateStore;
import java.time.*;
import java.util.*;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Durable global conservative reservations. No refunds, no provider reset
 * inference; operator must verify current free limits/window compatibility. */
@Component
public class CentralAiQuota {
    static final String COLLECTION="career_ai_quota",ID="groq-copilot-v1";
    private static final int COST=CentralAiPolicy.MINUTE_RESERVE;
    private static final int SPACING=CentralAiPolicy.CALL_SPACING_SECONDS;
    private final MongoTemplate mongo;
    private final AuthRateStore userLimits;
    private final Clock clock;
    private final HostedValidationLedger handover;
    private final HostedFullProviderLedgers fullLedgers;
    private volatile boolean localFault;
    @org.springframework.beans.factory.annotation.Autowired
    public CentralAiQuota(MongoTemplate mongo,AuthRateStore userLimits,HostedValidationLedger handover,HostedFullProviderLedgers fullLedgers){this(mongo,userLimits,Clock.systemUTC(),handover,fullLedgers);}
    public CentralAiQuota(MongoTemplate mongo,AuthRateStore userLimits){this(mongo,userLimits,Clock.systemUTC(),null);}
    CentralAiQuota(MongoTemplate mongo,AuthRateStore userLimits,Clock clock){this(mongo,userLimits,clock,null);}
    CentralAiQuota(MongoTemplate mongo,AuthRateStore userLimits,Clock clock,HostedValidationLedger handover){this(mongo,userLimits,clock,handover,null);}
    CentralAiQuota(MongoTemplate mongo,AuthRateStore userLimits,Clock clock,HostedValidationLedger handover,HostedFullProviderLedgers fullLedgers){this.mongo=mongo;this.userLimits=userLimits;this.clock=clock;this.handover=handover;this.fullLedgers=fullLedgers;}
    private static Query byId(){return Query.query(Criteria.where("_id").is(ID));}
    private static long count(Document r,String key,long max){
        Object value=r.get(key);if(!(value instanceof Integer||value instanceof Long))throw unavailable();
        long n=((Number)value).longValue();if(n<0||n>max)throw unavailable();return n;
    }
    private static Instant time(Document r,String key,boolean required){
        Object value=r.get(key);if(value==null&&!required)return null;if(!(value instanceof Date d))throw unavailable();return d.toInstant();
    }
    private static LocalDate day(Instant now){return now.atOffset(ZoneOffset.UTC).toLocalDate();}
    private static YearMonth month(Instant now){return YearMonth.from(day(now));}
    private Document initial(CentralAiPolicy.Configuration c,Instant now){
        return new Document("_id",ID).append("revision",0L).append("day",day(now).toString()).append("month",month(now).toString())
            .append("dailyRequests",c.baselineDailyRequests()).append("monthlyRequests",c.baselineMonthlyRequests())
            .append("dailyTokens",c.baselineDailyTokens()).append("monthlyTokens",c.baselineMonthlyTokens())
            .append("nextAllowedAt",Date.from(c.verifiedAt().plusSeconds(SPACING))).append("spacingSeconds",SPACING).append("blockedAt",null);
    }
    public String reserve(String account,CentralAiPolicy.Configuration c){
        if(localFault)throw unavailable();
        HostedValidationLedger ledgerScope=fullLedgers==null?handover:fullLedgers.select("groq",handover);
        boolean hosted=ledgerScope!=null&&ledgerScope.enabled();
        if(hosted)ledgerScope.requireProvider("groq",clock.instant());
        // Existing atomic hashed account window, no raw question or identifiers stored.
        userLimits.reserve("central-ai-copilot:"+account,c.userDailyRequests(),Duration.ofDays(1));
        try{
            for(int attempt=0;attempt<4;attempt++){
                Instant now=clock.instant();LocalDate today=day(now);YearMonth currentMonth=month(now);
                if(!day(c.verifiedAt()).equals(today)||c.verifiedAt().isAfter(now))throw unavailable();
                Document row=mongo.findOne(byId(),Document.class,COLLECTION);
                if(hosted)ledgerScope.requireGroq(row,c,now);
                if(!hosted&&row==null){try{mongo.insert(initial(c,now),COLLECTION);}catch(DuplicateKeyException concurrent){}row=mongo.findOne(byId(),Document.class,COLLECTION);}
                if(row==null||!ID.equals(row.get("_id")))throw unavailable();
                long revision=count(row,"revision",1_000_000_000L);
                if(revision>=1_000_000_000L)throw unavailable();
                Instant next=time(row,"nextAllowedAt",true),blocked=time(row,"blockedAt",false);
                // Existing v1 ledgers used 60 seconds from request start.
                // Do not discard old charged counters or shorten their pending wait.
                Object recordedSpacing=row.get("spacingSeconds");
                if(recordedSpacing==null)next=next.plusSeconds(SPACING-60);
                else if(!(recordedSpacing instanceof Integer||recordedSpacing instanceof Long)||((Number)recordedSpacing).longValue()!=SPACING)throw unavailable();
                if(blocked!=null&&(c.unblockReviewedAt()==null||!c.unblockReviewedAt().isAfter(blocked)))throw unavailable();
                Object pendingId=row.get("pendingId");Instant pendingAt=time(row,"pendingAt",false);
                if((pendingId==null)!=(pendingAt==null)||pendingId!=null&&(!(pendingId instanceof String id)||!InterviewPracticeState.validUuid(id)))throw unavailable();
                if(pendingAt!=null&&(c.unblockReviewedAt()==null||!c.unblockReviewedAt().isAfter(pendingAt.plusSeconds(SPACING))))throw unavailable();
                if(now.isBefore(next))throw exhausted();
                LocalDate priorDay=LocalDate.parse(row.getString("day"));YearMonth priorMonth=YearMonth.parse(row.getString("month"));
                if(priorDay.isAfter(today)||priorMonth.isAfter(currentMonth)||!YearMonth.from(priorDay).equals(priorMonth))throw unavailable();
                long dr=count(row,"dailyRequests",1_000_000),mr=count(row,"monthlyRequests",1_000_000),
                    dt=count(row,"dailyTokens",1_000_000_000),mt=count(row,"monthlyTokens",1_000_000_000);
                if(dr>mr||dt>mt)throw unavailable();
                dr=Math.max(priorDay.equals(today)?dr:0,c.baselineDailyRequests());
                dt=Math.max(priorDay.equals(today)?dt:0,c.baselineDailyTokens());
                mr=Math.max(Math.max(priorMonth.equals(currentMonth)?mr:0,c.baselineMonthlyRequests()),dr);
                mt=Math.max(Math.max(priorMonth.equals(currentMonth)?mt:0,c.baselineMonthlyTokens()),dt);
                if(dr>=c.dailyRequests()||mr>=c.monthlyRequests()||dt+COST>c.dailyTokens()||mt+COST>c.monthlyTokens())throw exhausted();
                String reservation=UUID.randomUUID().toString();
                Query cas=Query.query(Criteria.where("_id").is(ID).and("revision").is(revision));
                var result=mongo.updateFirst(cas,new Update().set("revision",revision+1).set("day",today.toString()).set("month",currentMonth.toString())
                    .set("dailyRequests",dr+1).set("monthlyRequests",mr+1).set("dailyTokens",dt+COST).set("monthlyTokens",mt+COST)
                    .set("nextAllowedAt",Date.from(now.plusSeconds(SPACING))).set("spacingSeconds",SPACING).set("pendingId",reservation).set("pendingAt",Date.from(now)),Document.class,COLLECTION);
                if(!result.wasAcknowledged())throw unavailable();
                if(result.getModifiedCount()==1){
                    if(!day(clock.instant()).equals(today))throw unavailable();
                    if(hosted)ledgerScope.requireProvider("groq",clock.instant());
                    return reservation;
                }
            }
            throw unavailable();
        }catch(ResponseStatusException known){throw known;}catch(RuntimeException failure){throw unavailable();}
    }
    /** Clear exactly the reservation after a definitive completion/no-send.
     * Ambiguity or rate limit records a shared durable operator-review block.
     * If completion cannot be acknowledged, the pre-call pending marker stays
     * in Mongo and blocks future sends across process restarts. */
    public void resolve(String reservation,boolean block){
        if(!InterviewPracticeState.validUuid(reservation))throw unavailable();
        try{
            Update update=new Update().unset("pendingId").unset("pendingAt").inc("revision",1L);
            if(block)update.max("blockedAt",Date.from(clock.instant()));
            var result=mongo.updateFirst(Query.query(Criteria.where("_id").is(ID).and("pendingId").is(reservation)),update,Document.class,COLLECTION);
            if(!result.wasAcknowledged()||result.getModifiedCount()!=1)throw unavailable();
        }catch(RuntimeException failure){localFault=true;throw unavailable();}
    }
    static ResponseStatusException unavailable(){return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Verified free AI capacity is unavailable. Local guidance remains available.");}
    private static ResponseStatusException exhausted(){return new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"The configured free AI request or token budget is not available yet.");}
}

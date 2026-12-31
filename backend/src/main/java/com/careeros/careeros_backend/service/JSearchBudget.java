package com.careeros.careeros_backend.service;

import org.bson.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import java.time.*;
import java.util.Date;
import java.util.List;

/** Conservative provider-attempt reservations, shared durably by jobs and
 * internships across instances. One verified billing interval at a time, no
 * guessed calendar reset, no refunds. Each row update is atomic; a failed
 * second reservation burns the first credit rather than risking an overrun. */
@Component
public class JSearchBudget {
    static final long DAILY_CAP=5, CYCLE_CAP=180;
    static final String COLLECTION="jsearch_request_budget", LEDGER="billing-cycle";
    private final MongoTemplate mongo;
    private final Policy policy;
    private final Clock clock;
    private final HostedValidationLedger handover;
    private final HostedFullProviderLedgers fullLedgers;
    private volatile boolean localFault;

    record Policy(long dailyCap,long cycleCap,Instant start,Instant end,long baselineUsed){
        boolean active(Instant now){return !now.isBefore(start)&&now.isBefore(end);}
        static Policy parse(String day,String cycle,String start,String end,String used){
            try{
                if(!day.matches("[0-9]+")||!cycle.matches("[0-9]+")||!used.matches("[0-9]+"))return null;
                long d=Long.parseLong(day),c=Long.parseLong(cycle),u=Long.parseLong(used);
                Instant from=Instant.parse(start),to=Instant.parse(end);
                Duration length=Duration.between(from,to);
                if(d<1||d>DAILY_CAP||c<1||c>CYCLE_CAP||u<0||u>200||from.getNano()!=0||to.getNano()!=0
                    ||length.compareTo(Duration.ofDays(27))<0||length.compareTo(Duration.ofDays(32))>0)return null;
                return new Policy(d,c,from,to,u);
            }catch(RuntimeException malformed){return null;}
        }
    }

    @Autowired public JSearchBudget(MongoTemplate mongo,
            @Value("${careeros.jsearch.daily-cap:5}") String daily,
            @Value("${careeros.jsearch.cycle-cap:180}") String cycle,
            @Value("${careeros.jsearch.cycle-start:}") String start,
            @Value("${careeros.jsearch.cycle-end:}") String end,
            @Value("${careeros.jsearch.cycle-used:}") String used,HostedValidationLedger handover,HostedFullProviderLedgers fullLedgers){
        this(mongo,Policy.parse(daily,cycle,start,end,used),Clock.systemUTC(),handover,fullLedgers);
    }
    JSearchBudget(MongoTemplate mongo,Policy policy,Clock clock){this(mongo,policy,clock,null);}
    JSearchBudget(MongoTemplate mongo,Policy policy,Clock clock,HostedValidationLedger handover){this(mongo,policy,clock,handover,null);}
    JSearchBudget(MongoTemplate mongo,Policy policy,Clock clock,HostedValidationLedger handover,HostedFullProviderLedgers fullLedgers){this.mongo=mongo;this.policy=policy;this.clock=clock;this.handover=handover;this.fullLedgers=fullLedgers;}
    public boolean fullInviteConfigured(){return fullLedgers!=null&&fullLedgers.fullConfigured();}
    private HostedValidationLedger selected(){return fullLedgers==null?handover:fullLedgers.select("jsearch",handover);}
    public boolean configured(){
        if(policy==null||!policy.active(clock.instant()))return false;
        if(fullLedgers!=null&&fullLedgers.fullConfigured())try{selected().requireProvider("jsearch",clock.instant());}catch(RuntimeException unavailable){return false;}
        return true;
    }
    int dailyCap(){return policy==null?(int)DAILY_CAP:(int)policy.dailyCap();}
    int cycleCap(){return policy==null?(int)CYCLE_CAP:(int)policy.cycleCap();}
    private Policy current(){if(policy==null||!policy.active(clock.instant()))throw unknown();return policy;}
    private static Query byId(String id){return Query.query(Criteria.where("_id").is(id));}
    private static Query cycleQuery(Policy p){return Query.query(Criteria.where("_id").is(LEDGER).and("start").is(Date.from(p.start())).and("end").is(Date.from(p.end())));}
    private static Long nonnegative(Object value,long max){
        if(!(value instanceof Long||value instanceof Integer))return null;
        long v=((Number)value).longValue();return v>=0&&v<=max?v:null;
    }
    private static boolean exact(Document row,Policy p){
        return row!=null&&LEDGER.equals(row.get("_id"))&&Date.from(p.start()).equals(row.get("start"))
            &&Date.from(p.end()).equals(row.get("end"));
    }
    private static long validated(Document row,Policy p){
        if(!exact(row,p)||!(row.get("blocked") instanceof Boolean)||row.get("pendingId")!=null||row.get("pendingAt")!=null)throw unknown();
        Long count=nonnegative(row.get("count"),200);
        if(count==null)throw unknown();
        return count;
    }
    /** Count overlapping old UTC day rows conservatively on first enable or a
     * verified new interval. Existing counters are never reset or deleted. */
    private long historical(Policy p){
        String first=p.start().atOffset(ZoneOffset.UTC).toLocalDate().toString();
        String last=p.end().minusNanos(1).atOffset(ZoneOffset.UTC).toLocalDate().toString();
        List<Document> rows=mongo.find(Query.query(Criteria.where("_id").gte(first).lte(last)).limit(34),Document.class,COLLECTION);
        if(rows.size()>33)throw unknown();
        long sum=0;
        for(Document row:rows){
            Object id=row.get("_id");
            if(!(id instanceof String day)||!day.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")||day.compareTo(first)<0||day.compareTo(last)>0)throw unknown();
            LocalDate.parse(day);Long count=nonnegative(row.get("count"),DAILY_CAP);
            if(count==null)throw unknown();sum+=count;
        }
        return Math.max(sum,p.baselineUsed());
    }
    private Document readCycle(){return mongo.findOne(byId(LEDGER),Document.class,COLLECTION);}
    private Document ensureCycle(Policy p){
        Document row=readCycle();
        if(row==null){
            var created=new Document("_id",LEDGER).append("start",Date.from(p.start())).append("end",Date.from(p.end()))
                .append("count",historical(p)).append("blocked",false);
            try{mongo.insert(created,COLLECTION);}catch(DuplicateKeyException concurrent){/* re-read winner */}
            row=readCycle();
        }
        if(!exact(row,p)){
            // Never allow a changed/overlapping anchor to reset a live ledger.
            if(row==null||!LEDGER.equals(row.get("_id"))||!(row.get("start") instanceof Date oldStart)||!(row.get("end") instanceof Date oldEnd)
                ||!oldStart.before(oldEnd)||oldEnd.toInstant().isAfter(p.start())||clock.instant().isBefore(oldEnd.toInstant())
                ||nonnegative(row.get("count"),200)==null||!(row.get("blocked") instanceof Boolean)||row.get("pendingId")!=null||row.get("pendingAt")!=null)throw unknown();
            Query previous=Query.query(Criteria.where("_id").is(LEDGER).and("start").is(oldStart).and("end").is(oldEnd).and("pendingId").is(null).and("pendingAt").is(null));
            var result=mongo.updateFirst(previous,new Update().set("start",Date.from(p.start())).set("end",Date.from(p.end()))
                .set("count",historical(p)).set("blocked",false),Document.class,COLLECTION);
            if(!result.wasAcknowledged())throw unknown();
            row=readCycle();
        }
        long count=validated(row,p);
        // Operator may later report greater provider usage. A lower baseline
        // can never refund/reset a prior reservation.
        if(p.baselineUsed()>count){
            var result=mongo.updateFirst(cycleQuery(p),new Update().max("count",p.baselineUsed()),Document.class,COLLECTION);
            if(!result.wasAcknowledged()||result.getMatchedCount()!=1)throw unknown();
            row=readCycle();validated(row,p);
        }
        return row;
    }
    /** Existing reviewed local/synthetic path. Full invite must use the
     * pending lifecycle so an omitted completion cannot authorize a call. */
    public void reserve(){reserveInternal(false);}
    public String reserveForRequest(){return reserveInternal(true);}
    private String reserveInternal(boolean durable){
        if(localFault||fullInviteConfigured()!=durable)throw unknown();
        Policy p=current();
        String day=LocalDate.now(clock.withZone(ZoneOffset.UTC)).toString();
        try{
            HostedValidationLedger ledgerScope=selected();
            boolean hosted=ledgerScope!=null&&ledgerScope.enabled();
            long dayFloor=0,cycleFloor=0,dayCap=p.dailyCap(),cycleCap=p.cycleCap();
            Document ledger,dayRow;
            if(hosted){
                ledgerScope.requireProvider("jsearch",clock.instant());
                ledger=readCycle();dayRow=mongo.findOne(byId(day),Document.class,COLLECTION);
                ledgerScope.requireJsearch(ledger,dayRow,p,clock.instant());
                dayFloor=ledgerScope.jsearchDailyFloor();cycleFloor=ledgerScope.jsearchCycleFloor();
                dayCap=ledgerScope.jsearchDailyCap(dayCap);cycleCap=ledgerScope.jsearchCycleCap(cycleCap);
            }else{
                ledger=ensureCycle(p);
                if(Boolean.TRUE.equals(ledger.get("blocked"))||validated(ledger,p)>=p.cycleCap())throw cycleUsed();
                var init=mongo.upsert(byId(day),new Update().setOnInsert("count",0L),Document.class,COLLECTION);
                if(!init.wasAcknowledged())throw unknown();
                dayRow=mongo.findOne(byId(day),Document.class,COLLECTION);
            }
            if(Boolean.TRUE.equals(ledger.get("blocked"))||validated(ledger,p)>=cycleCap)throw cycleUsed();
            if(dayRow==null||nonnegative(dayRow.get("count"),DAILY_CAP)==null)throw unknown();
            Query daily=Query.query(Criteria.where("_id").is(day).and("count").gte(dayFloor).lt(dayCap));
            var dayReserved=mongo.updateFirst(daily,new Update().inc("count",1L),Document.class,COLLECTION);
            if(!dayReserved.wasAcknowledged()||dayReserved.getModifiedCount()!=1L){
                Document stored=mongo.findOne(byId(day),Document.class,COLLECTION);
                Long used=stored==null?null:nonnegative(stored.get("count"),DAILY_CAP);
                if(used!=null&&used>=dayCap)throw new JSearchException(HttpStatus.TOO_MANY_REQUESTS,"Today's free search budget is used. Try again tomorrow UTC.");
                throw unknown();
            }
            Query available=cycleQuery(p).addCriteria(Criteria.where("count").gte(cycleFloor).lt(cycleCap).and("blocked").is(false)
                .and("pendingId").is(null).and("pendingAt").is(null));
            String reservation=durable?java.util.UUID.randomUUID().toString():null;
            Update charge=new Update().inc("count",1L);
            if(durable)charge.set("pendingId",reservation).set("pendingAt",Date.from(clock.instant()));
            var cycleReserved=mongo.updateFirst(available,charge,Document.class,COLLECTION);
            if(!cycleReserved.wasAcknowledged()||cycleReserved.getModifiedCount()!=1L){
                Document stored=readCycle();long count=validated(stored,p);
                if(Boolean.TRUE.equals(stored.get("blocked"))||count>=cycleCap)throw cycleUsed();
                throw unknown();
            }
            if(!p.active(clock.instant())||!day.equals(LocalDate.now(clock.withZone(ZoneOffset.UTC)).toString()))throw unknown();
            if(hosted)ledgerScope.requireProvider("jsearch",clock.instant());
            return reservation;
        }catch(JSearchException known){throw known;}
        catch(RuntimeException failure){throw unknown();}
    }
    /** Complete one exact full-scope cycle reservation. No active-window
     * requirement on completion: a response after expiry must still preserve
     * the charged counter and record any provider restriction. */
    public void completeRequest(String reservation,boolean block){
        if(!fullInviteConfigured()||policy==null||!InterviewPracticeState.validUuid(reservation))throw unknown();
        selected();
        try{
            Update update=new Update().unset("pendingId").unset("pendingAt");
            if(block)update.set("blocked",true);
            var result=mongo.updateFirst(cycleQuery(policy).addCriteria(Criteria.where("pendingId").is(reservation)),update,Document.class,COLLECTION);
            if(!result.wasAcknowledged()||result.getModifiedCount()!=1L)throw unknown();
        }catch(RuntimeException failure){localFault=true;throw unknown();}
    }
    /** Provider portal 429 means its free monthly quota may be exhausted.
     * Persist a shared block for the verified interval; never retry. */
    public Instant blockAfterProvider429(){
        Policy p=current();
        if(fullLedgers!=null&&fullLedgers.fullConfigured())selected(); // resolve even after provider expiry
        try{
            var result=mongo.updateFirst(cycleQuery(p),new Update().set("blocked",true),Document.class,COLLECTION);
            if(!result.wasAcknowledged()||result.getMatchedCount()!=1)throw unknown();
            return p.end();
        }catch(JSearchException known){throw known;}
        catch(RuntimeException failure){throw unknown();}
    }
    private static JSearchException cycleUsed(){return new JSearchException(HttpStatus.TOO_MANY_REQUESTS,"This verified free billing-cycle search budget is used or provider-blocked. Cached results may still be available. Check the provider dashboard before the next verified reset.");}
    private static JSearchException unknown(){return new JSearchException(HttpStatus.SERVICE_UNAVAILABLE,"Free search budget or billing-cycle reset cannot be verified. No external request was made.");}
}

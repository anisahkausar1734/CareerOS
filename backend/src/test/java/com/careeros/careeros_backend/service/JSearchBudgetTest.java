package com.careeros.careeros_backend.service;

import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.bson.BsonString;
import org.junit.jupiter.api.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class JSearchBudgetTest {
    static final String C=JSearchBudget.COLLECTION;
    static final Instant START=Instant.parse("2027-01-01T00:00:00Z"),END=Instant.parse("2027-02-01T00:00:00Z");
    static final class MutableClock extends Clock {
        final AtomicReference<Instant> now=new AtomicReference<>(START);
        @Override public ZoneId getZone(){return ZoneOffset.UTC;}
        @Override public Clock withZone(ZoneId zone){return this;}
        @Override public Instant instant(){return now.get();}
    }
    final MutableClock clock=new MutableClock();
    final MongoTemplate mongo=mock(MongoTemplate.class);
    final Map<String,Document> state=new HashMap<>();
    JSearchBudget.Policy policy(long daily,long cycle,long used){return new JSearchBudget.Policy(daily,cycle,START,END,used);}
    JSearchBudget budget(long daily,long cycle,long used){return new JSearchBudget(mongo,policy(daily,cycle,used),clock);}
    static int compare(Object a,Object b){
        if(a instanceof Number x&&b instanceof Number y)return Long.compare(x.longValue(),y.longValue());
        if(a instanceof String x&&b instanceof String y)return x.compareTo(y);
        return Integer.MIN_VALUE;
    }
    static boolean match(Document row,Document q){
        for(var e:q.entrySet()){
            Object actual=row.get(e.getKey()),expected=e.getValue();
            if(expected instanceof Document operators){
                for(var op:operators.entrySet()){
                    int c=compare(actual,op.getValue());if(c==Integer.MIN_VALUE)return false;
                    if(op.getKey().equals("$gte")&&c<0||op.getKey().equals("$lt")&&c>=0||op.getKey().equals("$lte")&&c>0)return false;
                }
            }else if(!Objects.equals(actual,expected))return false;
        }
        return true;
    }
    @BeforeEach void fixtures(){
        when(mongo.findOne(any(Query.class),eq(Document.class),eq(C))).thenAnswer(i->{
            synchronized(state){Document q=i.<Query>getArgument(0).getQueryObject();return state.values().stream().filter(r->match(r,q)).findFirst().map(Document::new).orElse(null);}
        });
        when(mongo.find(any(Query.class),eq(Document.class),eq(C))).thenAnswer(i->{
            synchronized(state){Document q=i.<Query>getArgument(0).getQueryObject();return state.values().stream().filter(r->match(r,q)).map(Document::new).toList();}
        });
        when(mongo.insert(any(Document.class),eq(C))).thenAnswer(i->{
            synchronized(state){Document row=i.getArgument(0);String id=row.getString("_id");if(state.putIfAbsent(id,new Document(row))!=null)throw new DuplicateKeyException("fixture");return row;}
        });
        when(mongo.upsert(any(Query.class),any(Update.class),eq(Document.class),eq(C))).thenAnswer(i->{
            synchronized(state){String id=i.<Query>getArgument(0).getQueryObject().getString("_id");if(state.containsKey(id))return UpdateResult.acknowledged(1,0L,null);
                state.put(id,new Document("_id",id).append("count",0L));return UpdateResult.acknowledged(0,0L,new BsonString(id));}
        });
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq(C))).thenAnswer(i->{
            synchronized(state){
                Document q=i.<Query>getArgument(0).getQueryObject(),update=i.<Update>getArgument(1).getUpdateObject();
                var row=state.values().stream().filter(r->match(r,q)).findFirst().orElse(null);
                if(row==null)return UpdateResult.acknowledged(0,0L,null);
                Document before=new Document(row);
                if(update.get("$set") instanceof Document set)row.putAll(set);
                if(update.get("$inc") instanceof Document inc)inc.forEach((k,v)->row.put(k,((Number)row.get(k)).longValue()+((Number)v).longValue()));
                if(update.get("$max") instanceof Document max)max.forEach((k,v)->{if(compare(row.get(k),v)<0)row.put(k,v);});
                return UpdateResult.acknowledged(1,before.equals(row)?0L:1L,null);
            }
        });
    }
    long used(String key){return ((Number)state.get(key).get("count")).longValue();}
    @Test void missingMalformedAndOutsideCycleFailClosedBeforeMongo(){
        assertNull(JSearchBudget.Policy.parse("5","180","","","0"));
        assertNull(JSearchBudget.Policy.parse("6","180",START.toString(),END.toString(),"0"));
        assertNull(JSearchBudget.Policy.parse("5","181",START.toString(),END.toString(),"0"));
        assertNull(JSearchBudget.Policy.parse("5","180",START.toString(),END.toString(),""));
        assertNull(JSearchBudget.Policy.parse("5","180",START.toString(),START.plusSeconds(86400).toString(),"0"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,assertThrows(JSearchException.class,()->new JSearchBudget(mongo,null,clock).reserve()).getStatus());
        clock.now.set(END);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,assertThrows(JSearchException.class,()->budget(5,180,0).reserve()).getStatus());
        verifyNoInteractions(mongo);
    }
    @Test void dailyAndCycleCapsSharedAcrossInstancesAndExistingAttempts(){
        state.put("2027-01-01",new Document("_id","2027-01-01").append("count",2L));
        var one=budget(5,5,2);var other=budget(5,5,2);
        one.reserve();other.reserve();one.reserve();assertEquals(5,used("2027-01-01"));assertEquals(5,used(JSearchBudget.LEDGER));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS,assertThrows(JSearchException.class,other::reserve).getStatus());
        clock.now.set(START.plus(Duration.ofDays(1)));assertEquals(HttpStatus.TOO_MANY_REQUESTS,assertThrows(JSearchException.class,other::reserve).getStatus());
        assertFalse(state.containsKey("2027-01-02"));
    }
    @Test void concurrentDailyLimitAndDayBoundary()throws Exception{
        ExecutorService executor=Executors.newFixedThreadPool(10);
        try{
            List<Future<Boolean>> attempts=new ArrayList<>();
            for(int n=0;n<20;n++)attempts.add(executor.submit(()->{try{budget(5,180,0).reserve();return true;}catch(JSearchException blocked){return false;}}));
            int allowed=0;for(var attempt:attempts)if(attempt.get(10,TimeUnit.SECONDS))allowed++;
            assertEquals(5,allowed);assertEquals(5,used("2027-01-01"));assertEquals(5,used(JSearchBudget.LEDGER));
            clock.now.set(START.plus(Duration.ofDays(1)));budget(5,180,0).reserve();
            assertEquals(1,used("2027-01-02"));assertEquals(6,used(JSearchBudget.LEDGER));
        }finally{executor.shutdownNow();}
    }
    @Test void provider429BlocksSharedCycleAndOnlyVerifiedNonoverlapRollsOver(){
        var one=budget(5,180,0);one.reserve();assertEquals(END,one.blockAfterProvider429());
        assertEquals(HttpStatus.TOO_MANY_REQUESTS,assertThrows(JSearchException.class,()->budget(5,180,0).reserve()).getStatus());
        assertEquals(1,used("2027-01-01"));assertTrue(state.get(JSearchBudget.LEDGER).getBoolean("blocked"));
        clock.now.set(END);
        var overlap=new JSearchBudget(mongo,new JSearchBudget.Policy(5,180,START.plus(Duration.ofDays(15)),END.plus(Duration.ofDays(15)),0),clock);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,assertThrows(JSearchException.class,overlap::reserve).getStatus());
        var next=new JSearchBudget(mongo,new JSearchBudget.Policy(5,180,END,Instant.parse("2027-03-01T00:00:00Z"),0),clock);
        next.reserve();assertEquals(1,used(JSearchBudget.LEDGER));assertEquals(1,used("2027-02-01"));assertFalse(state.get(JSearchBudget.LEDGER).getBoolean("blocked"));
    }
    @Test void malformedDailyCounterFailsWithoutCycleReservation(){
        state.put("2027-01-01",new Document("_id","2027-01-01").append("count",-1L));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,assertThrows(JSearchException.class,()->budget(5,180,0).reserve()).getStatus());
        assertFalse(state.containsKey(JSearchBudget.LEDGER));
    }
    @Test void greaterVerifiedBaselineNeverRefundsAndMalformedCountersFailClosed(){
        budget(5,180,7).reserve();assertEquals(8,used(JSearchBudget.LEDGER));
        budget(5,180,2).reserve();assertEquals(9,used(JSearchBudget.LEDGER));
        budget(5,180,12).reserve();assertEquals(13,used(JSearchBudget.LEDGER));
        state.get(JSearchBudget.LEDGER).put("count","broken");
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,assertThrows(JSearchException.class,()->budget(5,180,0).reserve()).getStatus());
        assertEquals(3,used("2027-01-01"));
    }
}

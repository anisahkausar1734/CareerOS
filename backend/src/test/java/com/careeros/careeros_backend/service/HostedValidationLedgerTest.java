package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.security.AuthRateStore;
import com.mongodb.client.result.UpdateResult;
import java.time.*;
import java.util.Date;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class HostedValidationLedgerTest {
    static final Instant NOW=CentralAiProtocolTest.NOW;
    static final Clock CLOCK=Clock.fixed(NOW,ZoneOffset.UTC);
    static final String PREFIX="careeros.hosted-validation.ledger.";
    static final String DAY="2026-12-27",HOUR="2026-12-27T12:00:00Z";
    static final Instant START=Instant.parse("2026-12-22T11:10:00Z"),END=Instant.parse("2027-01-22T11:10:00Z");
    HostedValidationLedger guard(MockEnvironment config,String provider){
        return new HostedValidationLedger(config,true,provider,NOW.plusSeconds(600),()->true,NOW);
    }
    MockEnvironment config(String max){
        return new MockEnvironment().withProperty(PREFIX+"day",DAY).withProperty(PREFIX+"max-additional-attempts",max);
    }
    MockEnvironment groqConfig(){
        return config("1").withProperty(PREFIX+"daily-requests","2").withProperty(PREFIX+"monthly-requests","3")
                .withProperty(PREFIX+"daily-tokens","14336").withProperty(PREFIX+"monthly-tokens","21504")
                .withProperty(PREFIX+"revision","6").withProperty(PREFIX+"next-allowed-at",NOW.minusSeconds(60).toString());
    }
    Document groqRow(){
        return new Document("_id",CentralAiQuota.ID).append("day",DAY).append("month","2026-12")
                .append("revision",6L).append("dailyRequests",2L).append("monthlyRequests",3L)
                .append("dailyTokens",14336L).append("monthlyTokens",21504L)
                .append("spacingSeconds",90).append("nextAllowedAt",Date.from(NOW.minusSeconds(60)));
    }
    Document jsearchRow(){
        return new Document("_id",JSearchBudget.LEDGER).append("start",Date.from(START)).append("end",Date.from(END))
                .append("blocked",false).append("count",5L);
    }
    Document jsearchDay(){return new Document("_id",DAY).append("count",2L);}
    HostedValidationLedger searchGuard(){
        return guard(config("1").withProperty(PREFIX+"daily-count","2").withProperty(PREFIX+"cycle-count","5"),"jsearch");
    }
    @Test void mandatoryFloorsBoundedConfigurationAndExpiryHeadroomFailClosed(){
        var active=new java.util.concurrent.atomic.AtomicBoolean(true);
        assertThrows(IllegalStateException.class,()->guard(config("1"),"groq"));
        assertThrows(IllegalStateException.class,()->guard(groqConfig().withProperty(PREFIX+"max-additional-attempts","2"),"groq"));
        var guard=new HostedValidationLedger(groqConfig(),true,"groq",NOW.plusSeconds(600),active::get,NOW);
        guard.requireProvider("groq",NOW);
        assertThrows(ResponseStatusException.class,()->guard.requireProvider("github",NOW));
        assertThrows(ResponseStatusException.class,()->guard.requireProvider("groq",NOW.plusSeconds(530)));
        active.set(false);
        assertThrows(ResponseStatusException.class,()->guard.requireProvider("groq",NOW));
    }
    @Test void groqRejectsMissingReducedLegacyOrAmbiguouslyPendingLedgerBeforeAnyGlobalWrite(){
        var guard=guard(groqConfig(),"groq");
        var mongo=mock(MongoTemplate.class);var user=mock(AuthRateStore.class);
        var q=new CentralAiQuota(mongo,user,CLOCK,guard);
        var c=CentralAiProtocolTest.config();
        for(Document invalid:new Document[]{null,groqRow().append("dailyTokens",0L),groqRow().append("revision",5L),
                groqRow().append("nextAllowedAt",Date.from(NOW.minusSeconds(61))),
                groqRow().append("blockedAt",Date.from(NOW.minusSeconds(1))),
                groqRow().append("pendingId","fixture"),groqRow().append("spacingSeconds",60),groqRow().append("day","2026-12-26")}){
            when(mongo.findOne(any(Query.class),eq(Document.class),eq(CentralAiQuota.COLLECTION))).thenReturn(invalid);
            assertEquals(503,assertThrows(ResponseStatusException.class,()->q.reserve("fixture",c)).getStatusCode().value());
        }
        verify(mongo,never()).insert(any(Document.class),anyString());
        verify(mongo,never()).updateFirst(any(Query.class),any(Update.class),eq(Document.class),anyString());
    }
    @Test void groqOneAdditionalReservationPreservesRevisionAndChargesFullConservativeTokens(){
        var guard=guard(groqConfig(),"groq");
        var mongo=mock(MongoTemplate.class);var user=mock(AuthRateStore.class);
        var q=new CentralAiQuota(mongo,user,CLOCK,guard);
        var c=CentralAiProtocolTest.config();
        Document row=groqRow();
        when(mongo.findOne(any(Query.class),eq(Document.class),eq(CentralAiQuota.COLLECTION))).thenReturn(row);
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq(CentralAiQuota.COLLECTION))).thenAnswer(i->{
            var query=i.<Query>getArgument(0).getQueryObject();assertEquals(6L,query.get("revision"));
            row.putAll((Document)i.<Update>getArgument(1).getUpdateObject().get("$set"));return UpdateResult.acknowledged(1,1L,null);
        });
        assertTrue(InterviewPracticeState.validUuid(q.reserve("fixture",c)));
        assertEquals(21504L,row.get("dailyTokens"));assertEquals(28672L,row.get("monthlyTokens"));
        assertEquals(3L,row.get("dailyRequests"));assertEquals(4L,row.get("monthlyRequests"));
        assertEquals(7L,row.get("revision"));
        row.remove("pendingId");row.remove("pendingAt"); // completed fixture, not a refund
        assertEquals(429,assertThrows(ResponseStatusException.class,()->q.reserve("fixture",c)).getStatusCode().value());
        verify(mongo,never()).insert(any(Document.class),anyString());
    }
    @Test void jsearchNeverInitializesMissingRowsOrRollsAnchorsAndRefusesLowerFloors(){
        var guard=searchGuard();var mongo=mock(MongoTemplate.class);
        var b=new JSearchBudget(mongo,new JSearchBudget.Policy(5,10,START,END,4),CLOCK,guard);
        for(Document invalid:new Document[]{null,jsearchRow().append("count",4L),jsearchRow().append("blocked",true),jsearchRow().append("start",Date.from(START.minusSeconds(1)))}){
            when(mongo.findOne(any(Query.class),eq(Document.class),eq(JSearchBudget.COLLECTION))).thenAnswer(i->
                JSearchBudget.LEDGER.equals(i.<Query>getArgument(0).getQueryObject().get("_id"))?invalid:jsearchDay());
            assertThrows(JSearchException.class,b::reserve);
            verify(mongo,never()).insert(any(Document.class),anyString());
            verify(mongo,never()).upsert(any(Query.class),any(Update.class),anyString());
            verify(mongo,never()).updateFirst(any(Query.class),any(Update.class),eq(Document.class),anyString());
            reset(mongo);
        }
        when(mongo.findOne(any(Query.class),eq(Document.class),eq(JSearchBudget.COLLECTION))).thenAnswer(i->
            JSearchBudget.LEDGER.equals(i.<Query>getArgument(0).getQueryObject().get("_id"))?jsearchRow():jsearchDay().append("count",1L));
        assertThrows(JSearchException.class,b::reserve);
        verify(mongo,never()).insert(any(Document.class),anyString());
        verify(mongo,never()).upsert(any(Query.class),any(Update.class),anyString());
        verify(mongo,never()).updateFirst(any(Query.class),any(Update.class),eq(Document.class),anyString());
    }
    @Test void jsearchAtomicBoundsAllowOnlyOneAdditionalDailyAndCycleReservation(){
        var guard=searchGuard();var mongo=mock(MongoTemplate.class);
        var b=new JSearchBudget(mongo,new JSearchBudget.Policy(5,10,START,END,4),CLOCK,guard);
        Document cy=jsearchRow(),dy=jsearchDay();
        when(mongo.findOne(any(Query.class),eq(Document.class),eq(JSearchBudget.COLLECTION))).thenAnswer(i->
            JSearchBudget.LEDGER.equals(i.<Query>getArgument(0).getQueryObject().get("_id"))?cy:dy);
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq(JSearchBudget.COLLECTION))).thenAnswer(i->{
            var q=i.<Query>getArgument(0).getQueryObject();boolean cycle=JSearchBudget.LEDGER.equals(q.get("_id"));
            var limits=(Document)q.get("count");assertEquals(cycle?5L:2L,limits.get("$gte"));assertEquals(cycle?6L:3L,limits.get("$lt"));
            Document row=cycle?cy:dy;row.put("count",((Number)row.get("count")).longValue()+1);
            return UpdateResult.acknowledged(1,1L,null);
        });
        b.reserve();assertEquals(6L,cy.get("count"));assertEquals(3L,dy.get("count"));
        assertThrows(JSearchException.class,b::reserve);
        verify(mongo,times(2)).updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq(JSearchBudget.COLLECTION));
        verify(mongo,never()).upsert(any(Query.class),any(Update.class),anyString());
    }
    @Test void githubRequiresCurrentHourExistingCountAndUsesAtomicAdditionalCap(){
        var guard=guard(config("7").withProperty(PREFIX+"hour",HOUR).withProperty(PREFIX+"hour-count","2"),"github");
        var mongo=mock(MongoTemplate.class);var b=new GitHubEvidenceBudget(mongo,guard,CLOCK);
        String collection="github_evidence_request_budget";
        when(mongo.findOne(any(Query.class),eq(Document.class),eq(collection))).thenReturn(null);
        assertEquals(503,assertThrows(ResponseStatusException.class,b::reserve).getStatusCode().value());
        Document row=new Document("_id",HOUR).append("count",1L);
        when(mongo.findOne(any(Query.class),eq(Document.class),eq(collection))).thenReturn(row);
        assertEquals(503,assertThrows(ResponseStatusException.class,b::reserve).getStatusCode().value());
        row.put("count",2L);
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq(collection))).thenAnswer(i->{
            Document c=(Document)i.<Query>getArgument(0).getQueryObject().get("count");
            assertEquals(2L,c.get("$gte"));assertEquals(9L,c.get("$lt"));return UpdateResult.acknowledged(1,1L,null);
        });
        b.reserve();verify(mongo,never()).upsert(any(Query.class),any(Update.class),anyString());
    }
    @Test void brevoRequiresTypedHashedBucketWithExactExpiryAndFloor(){
        long length=2592000;Instant start=Instant.ofEpochSecond(Math.floorDiv(NOW.getEpochSecond(),length)*length);
        var guard=guard(config("4").withProperty(PREFIX+"daily-count","2").withProperty(PREFIX+"period-count","3")
                .withProperty(PREFIX+"period-start",start.toString()),"mail");
        String key="mail-brevo-global-period",id="fixture";
        var row=new Document("_id",id).append("count",3L).append("expiresAt",Date.from(start.plusSeconds(length+3600)));
        guard.requireMail(row,key,id,200,length,NOW);
        assertEquals(3L,guard.mailFloor(key));assertEquals(7L,guard.mailCap(key,200));
        for(Document bad:new Document[]{null,new Document(row).append("count","3"),new Document(row).append("count",2L),new Document(row).append("expiresAt",Date.from(start))})
            assertThrows(ResponseStatusException.class,()->guard.requireMail(bad,key,id,200,length,NOW));
    }
}

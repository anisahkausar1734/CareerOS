package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.security.AuthRateStore;
import com.mongodb.client.result.UpdateResult;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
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

class HostedFullProviderLedgerTest {
    static final Instant NOW=CentralAiProtocolTest.NOW;
    static final Instant END=NOW.plusSeconds(600);
    static final Clock CLOCK=Clock.fixed(NOW,ZoneOffset.UTC);
    static final String DAY="2026-12-27",HOUR="2026-12-27T12:00:00Z";
    static final String ROOT="careeros.full-provider.";
    static final String GITHUB=GitHubEvidenceBudget.COLLECTION;
    static MockEnvironment values(String provider,String max){
        String p=ROOT+provider+".ledger.";
        var e=new MockEnvironment().withProperty(p+"day",DAY).withProperty(p+"max-additional-attempts",max);
        return switch(provider){
            case "jsearch" -> e.withProperty(p+"daily-count","0").withProperty(p+"cycle-count","4");
            case "github" -> e.withProperty(p+"hour",HOUR).withProperty(p+"hour-count","2");
            case "groq" -> e.withProperty(p+"daily-requests","2").withProperty(p+"monthly-requests","3")
                .withProperty(p+"daily-tokens","14336").withProperty(p+"monthly-tokens","21504")
                .withProperty(p+"revision","6").withProperty(p+"next-allowed-at",NOW.minusSeconds(60).toString());
            default -> e;
        };
    }
    static HostedValidationLedger ledger(String provider,String max,AtomicBoolean active){
        return new HostedValidationLedger(values(provider,max),true,provider,END,active::get,NOW,ROOT+provider+".ledger.",true);
    }
    static HostedFullProviderLedgers map(String provider,HostedValidationLedger scope){
        return new HostedFullProviderLedgers(true,Map.of(provider,scope));
    }
    @Test void independentScopeAndFullLimitsWithoutSyntheticFallback(){
        var active=new AtomicBoolean(true);
        var search=ledger("jsearch","5",active);var github=ledger("github","10",active);
        var all=new HostedFullProviderLedgers(true,Map.of("jsearch",search,"github",github));
        assertSame(search,all.select("jsearch",github));assertSame(github,all.select("github",search));
        assertThrows(ResponseStatusException.class,()->all.select("groq",search));
        assertEquals(5L,search.jsearchDailyCap(5));
        assertEquals(9L,search.jsearchCycleCap(180));
        assertEquals(12L,github.githubCap());
        assertThrows(IllegalStateException.class,()->ledger("jsearch","6",active));
        assertThrows(IllegalStateException.class,()->ledger("groq","6",active));
        assertThrows(IllegalStateException.class,()->new HostedValidationLedger(values("jsearch","5"),true,"jsearch",NOW.plusSeconds(3601),active::get,NOW,ROOT+"jsearch.ledger.",true));
        assertThrows(ResponseStatusException.class,()->search.requireProvider("github",NOW));
        active.set(false);
        assertThrows(ResponseStatusException.class,()->all.select("jsearch",github).requireProvider("jsearch",NOW));
        assertFalse(new HostedFullProviderLedgers(false,Map.of()).fullConfigured());
        assertSame(search,new HostedFullProviderLedgers(false,Map.of()).select("jsearch",search));
    }
    @Test void restartAfterProviderWindowExpiresDoesNotBlockDeterministicCohortStartup(){
        Instant start=Instant.parse("2026-12-30T10:10:00Z"),restart=start.plusSeconds(3600);
        var env=com.careeros.careeros_backend.config.HostedFullProviderPolicyTest.enable(
            com.careeros.careeros_backend.config.HostedFullInvitePolicyTest.valid(start)
                .withProperty("careeros.beta.expires-at",start.plusSeconds(7200).toString()),"github",start);
        // Fixed clock using the package-private policy test seam; no provider or DB.
        com.careeros.careeros_backend.config.HostedBetaPolicy beta=org.springframework.test.util.ReflectionTestUtils.invokeMethod(
            com.careeros.careeros_backend.config.HostedBetaPolicy.class,"from",env,Clock.fixed(restart,ZoneOffset.UTC));
        assertTrue(beta.active());assertTrue(beta.providerConfigured("github"));assertFalse(beta.providerActive("github"));
        var ledgers=new HostedFullProviderLedgers(env,beta,restart); // expired scope has no ledger config
        assertTrue(ledgers.fullConfigured());
        assertThrows(ResponseStatusException.class,()->ledgers.select("github",null));
    }
    @Test void absentOrExpiredFullProviderNoGlobalInitializationOrUserCharge(){
        var mongo=mock(MongoTemplate.class);var user=mock(AuthRateStore.class);
        var absent=new HostedFullProviderLedgers(true,Map.of());
        var searchPolicy=new JSearchBudget.Policy(5,180,Instant.parse("2026-12-22T11:10:00Z"),Instant.parse("2027-01-22T11:10:00Z"),4);
        var b=new JSearchBudget(mongo,searchPolicy,CLOCK,null,absent);
        assertFalse(b.configured());assertThrows(JSearchException.class,b::reserve);assertThrows(JSearchException.class,b::reserveForRequest);
        var q=new CentralAiQuota(mongo,user,CLOCK,null,absent);
        assertThrows(ResponseStatusException.class,()->q.reserve("fixture",CentralAiProtocolTest.config()));
        var g=new GitHubEvidenceBudget(mongo,null,CLOCK,absent);
        assertThrows(ResponseStatusException.class,g::reserve);assertThrows(ResponseStatusException.class,g::reserveForRequest);
        var expired=map("groq",ledger("groq","5",new AtomicBoolean(false)));
        assertThrows(ResponseStatusException.class,()->new CentralAiQuota(mongo,user,CLOCK,null,expired).reserve("fixture",CentralAiProtocolTest.config()));
        verifyNoInteractions(mongo,user);
    }
    @Test void fullJsearchRequiresTypedPreseedAndRetainsAbsoluteDayCycleCaps(){
        var mongo=mock(MongoTemplate.class);var scope=ledger("jsearch","5",new AtomicBoolean(true));
        Instant start=Instant.parse("2026-12-22T11:10:00Z"),end=Instant.parse("2027-01-22T11:10:00Z");
        var p=new JSearchBudget.Policy(5,180,start,end,4);
        var b=new JSearchBudget(mongo,p,CLOCK,null,map("jsearch",scope));
        Document cycle=new Document("_id",JSearchBudget.LEDGER).append("start",Date.from(start)).append("end",Date.from(end)).append("blocked",false).append("count",4L);
        Document day=new Document("_id",DAY).append("count",0L);
        when(mongo.findOne(any(Query.class),eq(Document.class),eq(JSearchBudget.COLLECTION))).thenAnswer(i->
            JSearchBudget.LEDGER.equals(i.<Query>getArgument(0).getQueryObject().get("_id"))?cycle:day);
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq(JSearchBudget.COLLECTION))).thenAnswer(i->{
            Document query=i.<Query>getArgument(0).getQueryObject();boolean c=JSearchBudget.LEDGER.equals(query.get("_id"));
            Document update=i.<Update>getArgument(1).getUpdateObject();
            if(update.containsKey("$inc")){
                assertEquals(c?9L:5L,((Document)query.get("count")).get("$lt"));
                Document row=c?cycle:day;row.put("count",((Number)row.get("count")).longValue()+1);
                if(c){assertNull(query.get("pendingId"));cycle.putAll((Document)update.get("$set"));}
            }else {
                assertEquals(cycle.get("pendingId"),query.get("pendingId"));
                cycle.remove("pendingId");cycle.remove("pendingAt");
            }
            return UpdateResult.acknowledged(1,1L,null);
        });
        for(int n=0;n<5;n++){String reservation=b.reserveForRequest();assertEquals(reservation,cycle.get("pendingId"));b.completeRequest(reservation,false);}
        assertEquals(9L,cycle.get("count"));assertEquals(5L,day.get("count"));
        assertThrows(JSearchException.class,b::reserveForRequest);
        verify(mongo,never()).insert(any(Document.class),anyString());
        verify(mongo,never()).upsert(any(Query.class),any(Update.class),anyString());
    }

    @Test void fullJsearchPendingAndBlockSurviveRestartAndResolveAfterExpiry(){
        var mongo=mock(MongoTemplate.class);var active=new AtomicBoolean(true);var scope=ledger("jsearch","5",active);
        var full=map("jsearch",scope);
        Instant start=Instant.parse("2026-12-22T11:10:00Z"),end=Instant.parse("2027-01-22T11:10:00Z");
        var p=new JSearchBudget.Policy(5,180,start,end,4);
        Document cycle=new Document("_id",JSearchBudget.LEDGER).append("start",Date.from(start)).append("end",Date.from(end)).append("blocked",false).append("count",4L);
        Document day=new Document("_id",DAY).append("count",0L);
        when(mongo.findOne(any(Query.class),eq(Document.class),eq(JSearchBudget.COLLECTION))).thenAnswer(i->
            JSearchBudget.LEDGER.equals(i.<Query>getArgument(0).getQueryObject().get("_id"))?cycle:day);
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq(JSearchBudget.COLLECTION))).thenAnswer(i->{
            Document query=i.<Query>getArgument(0).getQueryObject(),u=i.<Update>getArgument(1).getUpdateObject();
            boolean c=JSearchBudget.LEDGER.equals(query.get("_id"));
            if(u.containsKey("$inc")){
                Document row=c?cycle:day;row.put("count",((Number)row.get("count")).longValue()+1);
                if(c)cycle.putAll((Document)u.get("$set"));
            }else{
                assertEquals(cycle.get("pendingId"),query.get("pendingId"));
                assertEquals(Date.from(start),query.get("start"));assertEquals(Date.from(end),query.get("end"));
                cycle.remove("pendingId");cycle.remove("pendingAt");
                if(u.get("$set") instanceof Document set)cycle.putAll(set);
            }
            return UpdateResult.acknowledged(1,1L,null);
        });
        var b=new JSearchBudget(mongo,p,CLOCK,null,full);String first=b.reserveForRequest();
        assertEquals(first,cycle.get("pendingId"));assertEquals(5L,cycle.get("count"));
        var restarted=new JSearchBudget(mongo,p,CLOCK,null,full);
        assertThrows(JSearchException.class,restarted::reserveForRequest);
        active.set(false);b.completeRequest(first,true);assertTrue(cycle.getBoolean("blocked"));
        assertFalse(cycle.containsKey("pendingId"));assertEquals(5L,cycle.get("count"));
        active.set(true);assertThrows(JSearchException.class,restarted::reserveForRequest);
        verify(mongo,never()).upsert(any(Query.class),any(Update.class),anyString());
    }
    @Test void fullGroqExistingFloorFiveExtraAndNoUnblockOrLegacyUpgrade(){
        var scope=ledger("groq","5",new AtomicBoolean(true));
        var c=CentralAiProtocolTest.config();
        Document row=new Document("_id",CentralAiQuota.ID).append("day",DAY).append("month","2026-12").append("revision",6L)
            .append("dailyRequests",2L).append("monthlyRequests",3L).append("dailyTokens",14336L).append("monthlyTokens",21504L)
            .append("spacingSeconds",90).append("nextAllowedAt",Date.from(NOW.minusSeconds(60)));
        assertDoesNotThrow(()->scope.requireGroq(row,c,NOW));
        row.put("dailyRequests",6L);row.put("monthlyRequests",7L);
        row.put("dailyTokens",43008L);row.put("monthlyTokens",50176L);
        assertDoesNotThrow(()->scope.requireGroq(row,c,NOW));
        row.put("dailyRequests",7L);row.put("monthlyRequests",8L);
        assertEquals(429,assertThrows(ResponseStatusException.class,()->scope.requireGroq(row,c,NOW)).getStatusCode().value());
        row.put("pendingId",UUID.randomUUID().toString());row.put("pendingAt",Date.from(NOW));
        assertEquals(503,assertThrows(ResponseStatusException.class,()->scope.requireGroq(row,c,NOW)).getStatusCode().value());
    }
    @Test void githubPendingAndBlockedPersistAcrossInstancesAndCompleteAfterExpiry(){
        var mongo=mock(MongoTemplate.class);var active=new AtomicBoolean(true);
        var scope=ledger("github","10",active);var full=map("github",scope);
        Document row=new Document("_id",HOUR).append("count",2L).append("blocked",false);
        when(mongo.findOne(any(Query.class),eq(Document.class),eq(GITHUB))).thenReturn(row);
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq(GITHUB))).thenAnswer(i->{
            var q=i.<Query>getArgument(0).getQueryObject();var u=i.<Update>getArgument(1).getUpdateObject();
            if(u.containsKey("$inc")){
                assertEquals(false,q.get("blocked"));assertTrue(q.containsKey("pendingId"));assertNull(q.get("pendingId"));
                assertEquals(12L,((Document)q.get("count")).get("$lt"));
                row.put("count",((Number)row.get("count")).longValue()+1);
                row.putAll((Document)u.get("$set"));
            }else{
                assertEquals(row.get("pendingId"),q.get("pendingId"));
                row.remove("pendingId");row.remove("pendingAt");
                if(u.get("$set") instanceof Document set)row.putAll(set);
            }
            return UpdateResult.acknowledged(1,1L,null);
        });
        var b=new GitHubEvidenceBudget(mongo,null,CLOCK,full);
        String first=b.reserveForRequest();assertEquals(first,row.get("pendingId"));assertEquals(3L,row.get("count"));
        var restarted=new GitHubEvidenceBudget(mongo,null,CLOCK,full);
        assertEquals(503,assertThrows(ResponseStatusException.class,restarted::reserveForRequest).getStatusCode().value());
        b.completeRequest(first,false);
        assertFalse(row.containsKey("pendingId"));assertFalse(row.getBoolean("blocked"));
        String second=restarted.reserveForRequest();assertEquals(4L,row.get("count"));
        active.set(false); // known response can resolve its precise pending after expiry
        restarted.completeRequest(second,true);
        assertTrue(row.getBoolean("blocked"));assertFalse(row.containsKey("pendingId"));
        active.set(true);
        assertEquals(429,assertThrows(ResponseStatusException.class,()->new GitHubEvidenceBudget(mongo,null,CLOCK,full).reserveForRequest()).getStatusCode().value());
        verify(mongo,never()).upsert(any(Query.class),any(Update.class),anyString());
    }
    @Test void githubMissingTypedBlockOrFailedCompletionNeverSendsAgain(){
        var mongo=mock(MongoTemplate.class);var scope=ledger("github","10",new AtomicBoolean(true));var full=map("github",scope);
        var b=new GitHubEvidenceBudget(mongo,null,CLOCK,full);
        Document row=new Document("_id",HOUR).append("count",2L);
        when(mongo.findOne(any(Query.class),eq(Document.class),eq(GITHUB))).thenReturn(row);
        assertEquals(503,assertThrows(ResponseStatusException.class,b::reserveForRequest).getStatusCode().value());
        row.put("blocked",false);
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq(GITHUB))).thenAnswer(i->{
            Document u=i.<Update>getArgument(1).getUpdateObject();
            if(u.get("$set") instanceof Document set&&set.containsKey("pendingId")){
                row.putAll(set);return UpdateResult.acknowledged(1,1L,null);
            }
            return UpdateResult.acknowledged(0,0L,null);
        });
        String reservation=b.reserveForRequest();
        assertThrows(ResponseStatusException.class,()->b.completeRequest(reservation,false));
        assertEquals(reservation,row.get("pendingId"));
        assertThrows(ResponseStatusException.class,b::reserveForRequest);
        assertThrows(ResponseStatusException.class,()->new GitHubEvidenceBudget(mongo,null,CLOCK,full).reserveForRequest());
    }
}

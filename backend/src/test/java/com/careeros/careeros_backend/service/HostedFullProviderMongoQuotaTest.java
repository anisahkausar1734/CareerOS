package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.security.AuthRateStore;
import com.mongodb.client.MongoClients;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;import java.util.*;import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;

/** Actual ephemeral Mongo quota persistence/CAS test; no transport invocation. */
@EnabledIfEnvironmentVariable(named="CAREEROS_FULL_PROVIDER_FIXTURE_PORT",matches="[0-9]{5}")
class HostedFullProviderMongoQuotaTest {
 static final String DB="careeros_hosted_full_provider_fixture",DAY=HostedFullProviderLedgerTest.DAY,HOUR=HostedFullProviderLedgerTest.HOUR;
 static final Instant NOW=HostedFullProviderLedgerTest.NOW; static final Clock CLOCK=Clock.fixed(NOW,ZoneOffset.UTC);
 @Test void realMongoThreeIndependentDurablePendingAndNoRefund(){
  String port=System.getenv("CAREEROS_FULL_PROVIDER_FIXTURE_PORT");assertTrue(Integer.parseInt(port)>20000&&Integer.parseInt(port)<65536);assertTrue(Set.of("LOCAL_DISPOSABLE_TEST_ONLY","PUBLIC_CI_DISPOSABLE_TEST_ONLY").contains(System.getenv("CAREEROS_FULL_FIXTURE_MODE")));
  if("PUBLIC_CI_DISPOSABLE_TEST_ONLY".equals(System.getenv("CAREEROS_FULL_FIXTURE_MODE"))){assertEquals("true",System.getenv("GITHUB_ACTIONS"));assertTrue(Set.of("refs/heads/validation-full-provider-data","refs/heads/validation-email-allowlist").contains(System.getenv("GITHUB_REF")));assertEquals("anisahkausar1734/CareerOS",System.getenv("GITHUB_REPOSITORY"));}
  try(var client=MongoClients.create("mongodb://127.0.0.1:"+port+"/?directConnection=true&serverSelectionTimeoutMS=3000")){
   assertTrue(client.listDatabaseNames().into(new ArrayList<>()).stream().allMatch(x->Set.of("admin","local","config",DB).contains(x)));var mongo=new MongoTemplate(client,DB);assertTrue(mongo.getCollectionNames().isEmpty());
   var active=new AtomicBoolean(true);var all=new HostedFullProviderLedgers(true,Map.of("github",HostedFullProviderLedgerTest.ledger("github","10",active),"jsearch",HostedFullProviderLedgerTest.ledger("jsearch","5",active),"groq",HostedFullProviderLedgerTest.ledger("groq","5",active)));
   var gh=mongo.getCollection(GitHubEvidenceBudget.COLLECTION);gh.insertOne(new Document("_id",HOUR).append("count",2L).append("blocked",false));
   var github=new GitHubEvidenceBudget(mongo,null,CLOCK,all);String g=github.reserveForRequest();var ghrow=gh.find(new Document("_id",HOUR)).first();assertEquals(g,ghrow.getString("pendingId"));assertEquals(3L,((Number)ghrow.get("count")).longValue());assertThrows(ResponseStatusException.class,()->new GitHubEvidenceBudget(mongo,null,CLOCK,all).reserveForRequest());github.completeRequest(g,true);assertTrue(gh.find(new Document("_id",HOUR)).first().getBoolean("blocked"));assertThrows(ResponseStatusException.class,()->new GitHubEvidenceBudget(mongo,null,CLOCK,all).reserveForRequest());
   var search=mongo.getCollection(JSearchBudget.COLLECTION);Instant start=Instant.parse("2026-12-22T00:00:00Z"),end=Instant.parse("2027-01-22T00:00:00Z");search.insertOne(new Document("_id",JSearchBudget.LEDGER).append("start",Date.from(start)).append("end",Date.from(end)).append("count",4L).append("blocked",false));search.insertOne(new Document("_id",DAY).append("count",0L));
   var jp=new JSearchBudget.Policy(5,180,start,end,0);var j=new JSearchBudget(mongo,jp,CLOCK,null,all);String s=j.reserveForRequest();var cycle=search.find(new Document("_id",JSearchBudget.LEDGER)).first();assertEquals(s,cycle.getString("pendingId"));assertEquals(5L,((Number)cycle.get("count")).longValue());assertThrows(JSearchException.class,()->new JSearchBudget(mongo,jp,CLOCK,null,all).reserveForRequest());j.completeRequest(s,true);assertTrue(search.find(new Document("_id",JSearchBudget.LEDGER)).first().getBoolean("blocked"));assertEquals(1L,((Number)search.find(new Document("_id",DAY)).first().get("count")).longValue());assertThrows(JSearchException.class,()->new JSearchBudget(mongo,jp,CLOCK,null,all).reserveForRequest());
   var ai=mongo.getCollection(CentralAiQuota.COLLECTION);ai.insertOne(new Document("_id",CentralAiQuota.ID).append("day",DAY).append("month","2026-12").append("revision",6L).append("dailyRequests",2L).append("monthlyRequests",3L).append("dailyTokens",14336L).append("monthlyTokens",21504L).append("spacingSeconds",90).append("nextAllowedAt",Date.from(NOW.minusSeconds(60))));
   var q=new CentralAiQuota(mongo,new AuthRateStore(mongo),CLOCK,null,all);String a=q.reserve("fictional-owner",CentralAiProtocolTest.config());var airow=ai.find(new Document("_id",CentralAiQuota.ID)).first();assertEquals(a,airow.getString("pendingId"));assertEquals(3L,((Number)airow.get("dailyRequests")).longValue());assertEquals(14336L+CentralAiPolicy.MINUTE_RESERVE,((Number)airow.get("dailyTokens")).longValue());assertThrows(ResponseStatusException.class,()->new CentralAiQuota(mongo,new AuthRateStore(mongo),CLOCK,null,all).reserve("fictional-owner-2",CentralAiProtocolTest.config()));q.resolve(a,true);assertNotNull(ai.find(new Document("_id",CentralAiQuota.ID)).first().get("blockedAt"));assertThrows(ResponseStatusException.class,()->new CentralAiQuota(mongo,new AuthRateStore(mongo),CLOCK,null,all).reserve("fictional-owner-3",CentralAiProtocolTest.config()));
   assertEquals(3L,((Number)gh.find(new Document("_id",HOUR)).first().get("count")).longValue());assertEquals(5L,((Number)search.find(new Document("_id",JSearchBudget.LEDGER)).first().get("count")).longValue());assertEquals(3L,((Number)ai.find(new Document("_id",CentralAiQuota.ID)).first().get("dailyRequests")).longValue());
   System.out.println("PASS actual Mongo all three provider durable charged pending/block/owner quota across reconstructed services; no transport");
  }
 }
}

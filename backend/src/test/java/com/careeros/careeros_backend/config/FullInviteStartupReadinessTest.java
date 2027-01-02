package com.careeros.careeros_backend.config;
import com.mongodb.client.*;
import com.mongodb.client.model.CountOptions;
import com.careeros.careeros_backend.service.HostedBetaMailLedger;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.mock.web.*;
import java.time.Instant;import java.util.*;import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
class FullInviteStartupReadinessTest {
 @Test void noPublicFullAccessUntilReadinessAndUnknownDbFails()throws Exception{
  var env=HostedFullInvitePolicyTest.valid(Instant.now());var p=HostedPilotPolicy.from(env);var gate=new FullInviteStartupReadiness();var req=new MockHttpServletRequest("GET","/api/beta/status");req.addHeader("Host",p.host());var response=new MockHttpServletResponse();
  new HostedPilotRequestFilter(p,gate).doFilter(req,response,(r,s)->((MockHttpServletResponse)s).setStatus(204));assertEquals(503,response.getStatus());
  var mongo=mock(MongoTemplate.class);var collection=mock(MongoCollection.class);var indexes=mock(ListIndexesIterable.class);when(mongo.getCollection(anyString())).thenReturn(collection);when(collection.listIndexes()).thenReturn(indexes);when(indexes.maxTime(5,TimeUnit.SECONDS)).thenReturn(indexes);when(indexes.into(any())).thenReturn(new ArrayList<>());
  var runner=new FullInviteStartupReadiness.Preflight().fullInviteVerify(mongo,env,mock(HostedBetaMailLedger.class),gate);assertThrows(IllegalStateException.class,()->runner.run(null));assertFalse(gate.ready());
 }
 @SuppressWarnings({"unchecked","rawtypes"}) @Test void actualMetadataChecklistThenMailLedgerControlsAdmission()throws Exception{
  Instant now=Instant.now();var env=HostedFullInvitePolicyTest.valid(now);var gate=new FullInviteStartupReadiness();var mongo=mock(MongoTemplate.class);var collection=mock(MongoCollection.class);var indexes=mock(ListIndexesIterable.class);when(mongo.getCollection(anyString())).thenReturn(collection);when(collection.listIndexes()).thenReturn(indexes);when(indexes.maxTime(5,TimeUnit.SECONDS)).thenReturn(indexes);
  var all=DatabaseIndexReadiness.REQUIRED.stream().map(r->{Document i=new Document("key",new Document(r.field(),1));return r.ttl()?i.append("expireAfterSeconds",0):i.append("unique",true);}).toList();when(indexes.into(any())).thenReturn(new ArrayList<>(all));
  when(mongo.getCollectionNames()).thenReturn(Set.of("users","auth_rate_windows","resumes"));when(collection.countDocuments(any(org.bson.conversions.Bson.class),any(CountOptions.class))).thenReturn(0L);
  var find=mock(FindIterable.class);var cursor=mock(MongoCursor.class);when(collection.find()).thenReturn(find);when(collection.find(any(org.bson.conversions.Bson.class))).thenReturn(find);when(find.projection(any())).thenReturn(find);when(find.limit(6)).thenReturn(find);when(find.iterator()).thenReturn(cursor);when(cursor.hasNext()).thenReturn(false);
  var ledger=mock(HostedBetaMailLedger.class);doThrow(HostedBetaMailLedger.unavailable()).when(ledger).requireMail(any(),anyString(),anyString(),anyLong(),anyLong(),any());var runner=new FullInviteStartupReadiness.Preflight().fullInviteVerify(mongo,env,ledger,gate);assertThrows(IllegalStateException.class,()->runner.run(null));assertFalse(gate.ready());
  reset(ledger);runner.run(null);assertTrue(gate.ready());verify(ledger,atLeast(2)).requireMail(any(),anyString(),anyString(),anyLong(),anyLong(),any());
  var denied=new FullInviteStartupReadiness();when(mongo.getCollectionNames()).thenReturn(Set.of("unknown_private_records"));assertThrows(IllegalStateException.class,()->new FullInviteStartupReadiness.Preflight().fullInviteVerify(mongo,env,ledger,denied).run(null));assertFalse(denied.ready());
 }
 @Test void approvedEmailPendingAndVerifiedConsentStatesCannotBeConfused(){
  Instant now=Instant.now();var policy=HostedBetaPolicy.from(HostedFullInvitePolicyTest.valid(now).withProperty("careeros.full-invite.email-allowlisted-signup","true"));
  Date provisional=Date.from(now.minusSeconds(1)),actual=Date.from(now);
  Document pending=new Document("betaSignupAttestedAt",provisional).append("isEmailVerified",false);
  assertTrue(org.springframework.test.util.ReflectionTestUtils.<Boolean>invokeMethod(FullInviteStartupReadiness.Preflight.class,"consentState",policy,pending,null,null));
  assertFalse(org.springframework.test.util.ReflectionTestUtils.<Boolean>invokeMethod(FullInviteStartupReadiness.Preflight.class,"consentState",policy,pending,actual,actual));
  Document verified=new Document("betaSignupAttestedAt",provisional).append("isEmailVerified",true);
  assertTrue(org.springframework.test.util.ReflectionTestUtils.<Boolean>invokeMethod(FullInviteStartupReadiness.Preflight.class,"consentState",policy,verified,actual,actual));
  assertFalse(org.springframework.test.util.ReflectionTestUtils.<Boolean>invokeMethod(FullInviteStartupReadiness.Preflight.class,"consentState",policy,verified,null,null));
  assertFalse(org.springframework.test.util.ReflectionTestUtils.<Boolean>invokeMethod(FullInviteStartupReadiness.Preflight.class,"consentState",policy,new Document("isEmailVerified",true),actual,actual));
 }
}

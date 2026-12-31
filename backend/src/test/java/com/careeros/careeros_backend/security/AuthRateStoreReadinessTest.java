package com.careeros.careeros_backend.security;

import com.careeros.careeros_backend.model.AuthRateWindow;
import com.mongodb.client.result.UpdateResult;
import com.careeros.careeros_backend.service.HostedValidationLedger;
import com.careeros.careeros_backend.service.HostedBetaMailLedger;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AuthRateStoreReadinessTest {
    @Test void concurrentBucketCreationStillChargesConditionalAtomicCounter(){
        MongoTemplate mongo=mock(MongoTemplate.class);AuthRateStore rate=new AuthRateStore(mongo);
        when(mongo.upsert(any(Query.class),any(Update.class),eq(AuthRateWindow.class))).thenThrow(new DuplicateKeyException("fictional race"));
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(AuthRateWindow.class))).thenReturn(UpdateResult.acknowledged(1,1L,null));
        rate.reserveAt("fictional-bucket",3,Duration.ofMinutes(10),Instant.parse("2026-12-23T12:01:00Z"));
        verify(mongo).updateFirst(argThat(q->q.getQueryObject().containsKey("_id")&&q.getQueryObject().toJson().contains("$lt")),argThat(u->u.getUpdateObject().containsKey("$inc")),eq(AuthRateWindow.class));
    }
    @Test void exhaustedOrMissingBucketFailsClosedEvenAfterCreationRace(){
        MongoTemplate mongo=mock(MongoTemplate.class);AuthRateStore rate=new AuthRateStore(mongo);
        when(mongo.upsert(any(Query.class),any(Update.class),eq(AuthRateWindow.class))).thenThrow(new DuplicateKeyException("fictional race"));
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(AuthRateWindow.class))).thenReturn(UpdateResult.acknowledged(0,0L,null));
        var ex=assertThrows(ResponseStatusException.class,()->rate.reserveAt("fictional",1,Duration.ofMinutes(10),Instant.EPOCH));
        assertEquals(429,ex.getStatusCode().value());
    }
    @Test void unexpectedDatabaseFailureNeverBypassesRateLimitOrLeaksDetail(){
        MongoTemplate mongo=mock(MongoTemplate.class);AuthRateStore rate=new AuthRateStore(mongo);
        when(mongo.upsert(any(Query.class),any(Update.class),eq(AuthRateWindow.class))).thenThrow(new IllegalStateException("fictional secret"));
        var ex=assertThrows(ResponseStatusException.class,()->rate.reserveAt("fictional",1,Duration.ofMinutes(10),Instant.EPOCH));
        assertEquals(503,ex.getStatusCode().value());assertFalse(ex.getMessage().contains("fictional secret"));
        verify(mongo,never()).updateFirst(any(Query.class),any(Update.class),eq(AuthRateWindow.class));
    }

    @Test void hostedMailGlobalBudgetNeverCreatesBucketAndChecksExactBounds(){
        MongoTemplate mongo=mock(MongoTemplate.class);
        HostedValidationLedger guard=mock(HostedValidationLedger.class);
        when(guard.enabled()).thenReturn(true);
        String key="mail-brevo-global-daily";
        Instant now=Instant.parse("2026-12-23T12:01:00Z");
        String id=AuthDigests.sha256(key+"|"+(now.getEpochSecond()/86400*86400)+"|86400");
        AuthRateStore rate=new AuthRateStore(mongo,guard);
        doThrow(HostedValidationLedger.unavailable()).when(guard).requireMail(isNull(),eq(key),eq(id),eq(20L),eq(86400L),eq(now));
        assertEquals(503,assertThrows(ResponseStatusException.class,()->rate.reserveAt(key,20,Duration.ofDays(1),now)).getStatusCode().value());
        verify(mongo,never()).upsert(any(Query.class),any(Update.class),eq(AuthRateWindow.class));
        verify(mongo,never()).updateFirst(any(Query.class),any(Update.class),eq(AuthRateWindow.class));
        when(mongo.findOne(any(Query.class),eq(Document.class),eq("auth_rate_windows"))).thenReturn(new Document("_id",id));
        when(guard.mailFloor(key)).thenReturn(2L);when(guard.mailCap(key,20)).thenReturn(6L);
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(AuthRateWindow.class))).thenAnswer(i->{
            Document q=i.<Query>getArgument(0).getQueryObject();
            assertEquals(id,q.get("_id"));
            assertEquals(2L,((Document)q.get("count")).get("$gte"));
            assertEquals(6L,((Document)q.get("count")).get("$lt"));
            assertNotNull(q.get("expiresAt"));return UpdateResult.acknowledged(1,1L,null);
        });
        rate.reserveAt(key,20,Duration.ofDays(1),now);
        verify(mongo,never()).upsert(any(Query.class),any(Update.class),eq(AuthRateWindow.class));
    }

    @Test void betaMailNeverUpsertsGlobalBucketsAndEnforcesAtomicPeriodCap(){
        MongoTemplate mongo=mock(MongoTemplate.class);
        HostedBetaMailLedger beta=mock(HostedBetaMailLedger.class);
        when(beta.enabled()).thenReturn(true);
        HostedValidationLedger validation=mock(HostedValidationLedger.class);
        AuthRateStore rate=new AuthRateStore(mongo,validation,beta);
        String key="mail-brevo-global-period";
        Instant now=Instant.parse("2026-12-29T12:00:00Z");
        String id=AuthDigests.sha256(key+"|"+(now.getEpochSecond()/2592000*2592000)+"|2592000");
        doThrow(HostedBetaMailLedger.unavailable()).when(beta).requireMail(isNull(),eq(key),eq(id),eq(200L),eq(2592000L),eq(now));
        assertEquals(503,assertThrows(ResponseStatusException.class,()->rate.reserveAt(key,200,Duration.ofDays(30),now)).getStatusCode().value());
        verify(mongo,never()).upsert(any(Query.class),any(Update.class),eq(AuthRateWindow.class));
        verify(mongo,never()).updateFirst(any(Query.class),any(Update.class),eq(AuthRateWindow.class));
        when(mongo.findOne(any(Query.class),eq(Document.class),eq("auth_rate_windows"))).thenReturn(new Document("_id",id));
        when(beta.floor(key,now)).thenReturn(6L);when(beta.cap(key,200,now)).thenReturn(26L);
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(AuthRateWindow.class))).thenAnswer(i->{
            var q=i.<Query>getArgument(0).getQueryObject();assertEquals(id,q.get("_id"));
            assertEquals(6L,((Document)q.get("count")).get("$gte"));assertEquals(26L,((Document)q.get("count")).get("$lt"));
            assertNotNull(q.get("expiresAt"));return UpdateResult.acknowledged(1,0L,null);
        });
        assertEquals(429,assertThrows(ResponseStatusException.class,()->rate.reserveAt(key,200,Duration.ofDays(30),now)).getStatusCode().value());
        verify(mongo,never()).upsert(any(Query.class),any(Update.class),eq(AuthRateWindow.class));
        when(validation.enabled()).thenReturn(true);
        assertEquals(503,assertThrows(ResponseStatusException.class,()->rate.reserveAt(key,200,Duration.ofDays(30),now)).getStatusCode().value());
    }
}

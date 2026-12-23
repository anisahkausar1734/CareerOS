package com.careeros.careeros_backend.security;

import com.careeros.careeros_backend.model.AuthRateWindow;
import com.mongodb.client.result.UpdateResult;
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
}

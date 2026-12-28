package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.security.AuthRateStore;
import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
class CentralAiQuotaTest {
    final MongoTemplate mongo=mock(MongoTemplate.class);
    final AuthRateStore user=mock(AuthRateStore.class);
    final Instant now=CentralAiProtocolTest.NOW;
    final CentralAiQuota quota=new CentralAiQuota(mongo,user,Clock.fixed(now,ZoneOffset.UTC));
    Document row(){
        return new Document("_id",CentralAiQuota.ID).append("revision",1L).append("day","2026-12-27").append("month","2026-12")
            .append("dailyRequests",0L).append("monthlyRequests",0L).append("dailyTokens",0L).append("monthlyTokens",0L)
            .append("spacingSeconds",90).append("nextAllowedAt",Date.from(now.minusSeconds(2))).append("blockedAt",null);
    }
    @Test void reserveAtomicallyChargesBothWindowsAndPersistsPendingBeforeSend(){
        when(mongo.findOne(any(Query.class),eq(Document.class),eq(CentralAiQuota.COLLECTION))).thenReturn(row());
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq(CentralAiQuota.COLLECTION))).thenAnswer(i->{
            Document query=i.<Query>getArgument(0).getQueryObject(),update=i.<Update>getArgument(1).getUpdateObject();
            if(query.containsKey("revision")){
                var set=(Document)update.get("$set");assertEquals(1L,set.get("dailyRequests"));assertEquals(1L,set.get("monthlyRequests"));
                assertEquals(7168L,set.get("dailyTokens"));assertEquals(7168L,set.get("monthlyTokens"));assertNotNull(set.get("pendingId"));
                assertEquals(Date.from(now.plusSeconds(90)),set.get("nextAllowedAt"));
            }else {assertNotNull(query.get("pendingId"));assertTrue(update.containsKey("$unset"));assertTrue(update.containsKey("$max"));}
            return UpdateResult.acknowledged(1,1L,null);
        });
        String reservation=quota.reserve("owner",CentralAiProtocolTest.config());assertTrue(InterviewPracticeState.validUuid(reservation));
        quota.resolve(reservation,true);verify(user).reserve("central-ai-copilot:owner",2,Duration.ofDays(1));
    }
    @Test void pendingOrBlockedOrBudgetExhaustedCannotReserve(){
        for(Document invalid:List.of(row().append("pendingId",UUID.randomUUID().toString()).append("pendingAt",Date.from(now.minusSeconds(120))),
          row().append("blockedAt",Date.from(now.minusSeconds(120))),row().append("dailyRequests",4L).append("monthlyRequests",4L))){
            when(mongo.findOne(any(Query.class),eq(Document.class),eq(CentralAiQuota.COLLECTION))).thenReturn(invalid);
            assertThrows(ResponseStatusException.class,()->quota.reserve("owner",CentralAiProtocolTest.config()));
        }
        verify(mongo,never()).updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq(CentralAiQuota.COLLECTION));
    }
    @Test void inconclusiveResolutionDoesNotPermitAnotherReservation(){
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq(CentralAiQuota.COLLECTION))).thenReturn(UpdateResult.acknowledged(0,0L,null));
        assertThrows(ResponseStatusException.class,()->quota.resolve(UUID.randomUUID().toString(),false));
        assertThrows(ResponseStatusException.class,()->quota.reserve("owner",CentralAiProtocolTest.config()));
        verifyNoInteractions(user);
    }
    @Test void legacyQuotaDoesNotShortenOldWindowOrResetOldCharges(){
        var old=row();old.remove("spacingSeconds");old.put("dailyTokens",9216L);old.put("monthlyTokens",9216L);
        when(mongo.findOne(any(Query.class),eq(Document.class),eq(CentralAiQuota.COLLECTION))).thenReturn(old);
        assertEquals(429,assertThrows(ResponseStatusException.class,()->quota.reserve("owner",CentralAiProtocolTest.config())).getStatusCode().value());
        old.put("nextAllowedAt",Date.from(now.minusSeconds(31)));
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq(CentralAiQuota.COLLECTION))).thenAnswer(i->{
            var set=(Document)i.<Update>getArgument(1).getUpdateObject().get("$set");
            assertEquals(16384L,set.get("dailyTokens"));assertEquals(16384L,set.get("monthlyTokens"));
            assertEquals(90,set.get("spacingSeconds"));return UpdateResult.acknowledged(1,1L,null);
        });
        assertTrue(InterviewPracticeState.validUuid(quota.reserve("owner",CentralAiProtocolTest.config())));
    }
}

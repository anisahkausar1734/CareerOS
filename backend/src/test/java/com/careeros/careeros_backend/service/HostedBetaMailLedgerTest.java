package com.careeros.careeros_backend.service;

import java.time.*;
import java.util.Date;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class HostedBetaMailLedgerTest {
    private static final String PREFIX="careeros.beta.ledger.";
    private static final String DAILY="mail-brevo-global-daily",PERIOD="mail-brevo-global-period";
    private static final Instant START=Instant.parse("2026-12-27T23:50:00Z"),END=START.plus(Duration.ofHours(48));
    private static final Instant BUCKET=Instant.parse("2026-12-03T00:00:00Z");
    private static MockEnvironment config(){
        return new MockEnvironment().withProperty(PREFIX+"starts-at",START.toString())
            .withProperty(PREFIX+"period-start",BUCKET.toString()).withProperty(PREFIX+"daily-count","2")
            .withProperty(PREFIX+"period-count","6").withProperty(PREFIX+"max-additional-attempts","20");
    }
    private static HostedBetaMailLedger ledger(Instant now){
        return new HostedBetaMailLedger(config(),true,()->true,START,END,now);
    }
    private static Document bucket(String id,long count,long length,Instant now){
        long start=Math.floorDiv(now.getEpochSecond(),length)*length;
        return new Document("_id",id).append("count",count).append("expiresAt",Date.from(Instant.ofEpochSecond(start+length+3600)));
    }
    @Test void inactiveLocalDoesNotRequireNewProperties(){
        assertFalse(new HostedBetaMailLedger(new MockEnvironment(),false,()->false,Instant.EPOCH,Instant.EPOCH,START).enabled());
    }
    @Test void quotaHandoverRequiresExplicitFixedBoundsAndSameOriginalPeriod(){
        assertThrows(IllegalStateException.class,()->new HostedBetaMailLedger(new MockEnvironment(),true,()->true,START,END,START));
        assertThrows(IllegalStateException.class,()->new HostedBetaMailLedger(config().withProperty(PREFIX+"max-additional-attempts","21"),true,()->true,START,END,START));
        assertThrows(IllegalStateException.class,()->new HostedBetaMailLedger(config().withProperty(PREFIX+"starts-at",START.minusSeconds(1).toString()),true,()->true,START,END,START));
        assertThrows(IllegalStateException.class,()->new HostedBetaMailLedger(config().withProperty(PREFIX+"period-count","1"),true,()->true,START,END,START));
        assertThrows(IllegalStateException.class,()->new HostedBetaMailLedger(config().withProperty(PREFIX+"period-start",BUCKET.plus(Duration.ofDays(1)).toString()),true,()->true,START,END,START));
        assertThrows(IllegalStateException.class,()->new HostedBetaMailLedger(config(),true,()->true,START,START.plus(Duration.ofHours(73)),START));
        Instant crossing=Instant.parse("2026-12-31T12:00:00Z");
        assertThrows(IllegalStateException.class,()->new HostedBetaMailLedger(config().withProperty(PREFIX+"starts-at",crossing.toString()),true,()->true,crossing,crossing.plus(Duration.ofHours(48)),crossing));
    }
    @Test void currentDayAndLaterDayRequireExistingExactRowsNoMissingOrLowerFloor(){
        var guard=ledger(START);
        var first=bucket("first",2,86400,START);
        guard.requireMail(first,DAILY,"first",20,86400,START);
        for(Document invalid:new Document[]{null,new Document(first).append("count",1L),
            new Document(first).append("count","2"),new Document(first).append("expiresAt",Date.from(START))})
            assertEquals(503,assertThrows(ResponseStatusException.class,()->guard.requireMail(invalid,DAILY,"first",20,86400,START)).getStatusCode().value());
        Instant later=START.plus(Duration.ofHours(1));
        assertEquals(0L,guard.floor(DAILY,later));
        guard.requireMail(bucket("later",0,86400,later),DAILY,"later",20,86400,later);
        assertThrows(ResponseStatusException.class,()->guard.requireMail(null,DAILY,"later",20,86400,later));
        assertThrows(ResponseStatusException.class,()->guard.requireMail(first,DAILY,"first",20,86400,later));
    }
    @Test void restartLaterDayDoesNotRaiseFixedPeriodCapOrLoseInitialHandoverFloor(){
        Instant later=START.plus(Duration.ofHours(1));
        var guard=ledger(later);
        assertEquals(6L,guard.floor(PERIOD,later));
        assertEquals(26L,guard.cap(PERIOD,200,later));
        assertEquals(20L,guard.cap(DAILY,20,later));
        assertThrows(ResponseStatusException.class,()->guard.requireMail(bucket("p",5,2592000,later),PERIOD,"p",200,2592000,later));
        guard.requireMail(bucket("p",26,2592000,later),PERIOD,"p",200,2592000,later);
        assertEquals(26L,guard.cap(PERIOD,200,later)); // atomic update refuses count >= cap
    }
    @Test void expiredOrNearlyExpiredOrInactiveNeverPermitsMail(){
        AtomicBoolean active=new AtomicBoolean(true);
        var guard=new HostedBetaMailLedger(config(),true,active::get,START,END,START);
        guard.requireActive(END.minusSeconds(71));
        assertThrows(ResponseStatusException.class,()->guard.requireActive(END.minusSeconds(70)));
        assertThrows(ResponseStatusException.class,()->guard.requireActive(START.minusSeconds(1)));
        active.set(false);
        assertThrows(ResponseStatusException.class,()->guard.requireActive(START));
    }
}

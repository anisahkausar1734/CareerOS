package com.careeros.careeros_backend.sessionvalidation;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.csrf.DefaultCsrfToken;

class StrictMongoSessionRepositoryTest {
    private static final class MutableClock extends Clock {
        Instant now=Instant.parse("2026-12-22T12:00:00Z");
        public ZoneId getZone(){return ZoneId.of("UTC");}
        public Clock withZone(ZoneId zone){return this;}
        public Instant instant(){return now;}
    }
    private static final class MemoryStore implements StrictMongoSessionRepository.Store {
        final Map<String,Document> rows=new HashMap<>();
        public synchronized Document find(String key){var d=rows.get(key);return d==null?null:new Document(d);}
        public synchronized void insert(Document d){if(rows.putIfAbsent(d.getString("_id"),new Document(d))!=null)throw new IllegalStateException("duplicate");}
        public synchronized boolean replace(Document d,long expected,Instant now){
            Document old=rows.get(d.getString("_id"));
            if(old==null||old.getLong("revision")!=expected||!old.getDate("expiresAt").toInstant().isAfter(now))return false;
            rows.put(d.getString("_id"),new Document(d));return true;
        }
        public synchronized void delete(String key){rows.remove(key);}
        public void ensureIndexes(){}
    }
    private static void auth(org.springframework.session.Session s,Instant now,long version){
        s.setAttribute(StrictSessionCodec.CONTEXT,new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated("fiction@example.test",null,List.of(new SimpleGrantedAuthority("ROLE_STUDENT")))));
        s.setAttribute(StrictSessionCodec.ACCOUNT,"fictional-account-id");
        s.setAttribute(StrictSessionCodec.VERSION,version);
        s.setAttribute(StrictSessionCodec.ISSUED,now.toEpochMilli());
    }
    @Test void twoRepositoryInstancesShareStrictBsonAndNeverStoreCookieId(){
        var store=new MemoryStore();var clock=new MutableClock();
        var a=new StrictMongoSessionRepository(store,clock);var b=new StrictMongoSessionRepository(store,clock);
        var guest=a.createSession();String guestId=guest.getId(),csrf=UUID.randomUUID().toString();
        guest.setAttribute(StrictSessionCodec.CSRF,new DefaultCsrfToken("X-CSRF-TOKEN","_csrf",csrf));a.save(guest);
        DefaultCsrfToken restored=b.findById(guestId).getAttribute(StrictSessionCodec.CSRF);assertEquals(csrf,restored.getToken());
        a.deleteById(guestId);
        var signed=a.createSession();
        clock.now=clock.now.plusMillis(1);auth(signed,clock.instant(),0L);a.save(signed);
        String id=signed.getId();String hash=StrictSessionCodec.hashId(id);
        assertNotEquals(id,hash);assertFalse(store.rows.get(hash).toJson().contains(id));assertNull(b.findById(guestId));
        var loaded=b.findById(id);assertNotNull(loaded);
        assertEquals(0L,(Long)loaded.getAttribute(StrictSessionCodec.VERSION));
        assertEquals("fictional-account-id",loaded.getAttribute(StrictSessionCodec.ACCOUNT));
        SecurityContextImpl context=loaded.getAttribute(StrictSessionCodec.CONTEXT);
        assertEquals("fiction@example.test",context.getAuthentication().getName());assertNull(context.getAuthentication().getCredentials());
        assertEquals(1L,store.rows.get(hash).getLong("revision"));
    }
    @Test void staleCasCannotOverwriteOrResurrectLogout(){
        var store=new MemoryStore();var clock=new MutableClock();var a=new StrictMongoSessionRepository(store,clock);var b=new StrictMongoSessionRepository(store,clock);
        var signed=a.createSession();auth(signed,clock.instant(),1L);a.save(signed);String id=signed.getId();
        var old=b.findById(id);var winner=a.findById(id);
        clock.now=clock.now.plusSeconds(1);winner.setLastAccessedTime(clock.instant());a.save(winner);
        b.save(old);assertEquals(2L,store.rows.get(StrictSessionCodec.hashId(id)).getLong("revision"));
        assertEquals(clock.instant(),old.getLastAccessedTime());
        var inFlight=b.findById(id);a.deleteById(id);
        assertThrows(ConcurrentModificationException.class,()->b.save(inFlight));
        assertThrows(ConcurrentModificationException.class,()->b.save(inFlight));assertNull(a.findById(id));assertTrue(store.rows.isEmpty());
    }
    @Test void differingSecurityStateCannotOverwriteEvenWithNewerAccess(){
        var store=new MemoryStore();var clock=new MutableClock();var a=new StrictMongoSessionRepository(store,clock);var b=new StrictMongoSessionRepository(store,clock);
        var s=a.createSession();a.save(s);String id=s.getId();var stale=a.findById(id);var winner=b.findById(id);
        String newCsrf=UUID.randomUUID().toString();winner.setAttribute(StrictSessionCodec.CSRF,new DefaultCsrfToken("X-CSRF-TOKEN","_csrf",newCsrf));b.save(winner);
        clock.now=clock.now.plusSeconds(1);stale.setLastAccessedTime(clock.instant());
        assertThrows(ConcurrentModificationException.class,()->a.save(stale));
        DefaultCsrfToken token=a.findById(id).getAttribute(StrictSessionCodec.CSRF);assertEquals(newCsrf,token.getToken());
    }

    @Test void validationIdleConfigurationIsBoundedAndOldConfigurationIsNotRestored(){
        var store=new MemoryStore();var clock=new MutableClock();
        assertThrows(IllegalArgumentException.class,()->new StrictMongoSessionRepository(store,clock,java.time.Duration.ofSeconds(4)));
        assertThrows(IllegalArgumentException.class,()->new StrictMongoSessionRepository(store,clock,java.time.Duration.ofSeconds(1201)));
        var a=new StrictMongoSessionRepository(store,clock,java.time.Duration.ofSeconds(5));var s=a.createSession();a.save(s);
        assertNull(new StrictMongoSessionRepository(store,clock).findById(s.getId()));
        clock.now=clock.now.plusSeconds(5);assertNull(a.findById(s.getId()));
    }
    @Test void idleAndAbsoluteExpiryCannotBeExtendedIndefinitely(){
        var store=new MemoryStore();var clock=new MutableClock();var a=new StrictMongoSessionRepository(store,clock);var b=new StrictMongoSessionRepository(store,clock);
        var guest=a.createSession();a.save(guest);clock.now=clock.now.plusSeconds(1200);assertNull(b.findById(guest.getId()));
        var signed=a.createSession();auth(signed,clock.instant(),1L);a.save(signed);String id=signed.getId();
        for(int i=0;i<47;i++){clock.now=clock.now.plusSeconds(600);var next=b.findById(id);assertNotNull(next);next.setLastAccessedTime(clock.instant());b.save(next);}
        clock.now=clock.now.plusSeconds(600);assertNull(a.findById(id));
    }
    @Test void unknownAttributesAndTamperedRowsFailClosed(){
        var store=new MemoryStore();var clock=new MutableClock();var a=new StrictMongoSessionRepository(store,clock);
        var unsafe=a.createSession();unsafe.setAttribute("unexpected",new Object());assertThrows(IllegalArgumentException.class,()->a.save(unsafe));assertTrue(store.rows.isEmpty());
        var signed=a.createSession();auth(signed,clock.instant(),0L);a.save(signed);String key=StrictSessionCodec.hashId(signed.getId());
        Document row=store.rows.get(key);row.append("unknown",true);assertNull(a.findById(signed.getId()));row.remove("unknown");
        ((Document)row.get("authentication")).put("authVersion","0");assertNull(a.findById(signed.getId()));
        assertNull(a.findById("invalid"));
    }
}

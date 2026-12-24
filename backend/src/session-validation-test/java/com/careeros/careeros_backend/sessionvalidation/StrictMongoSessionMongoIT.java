package com.careeros.careeros_backend.sessionvalidation;

import com.careeros.careeros_backend.config.SessionValidationPolicy;
import com.mongodb.ConnectionString;
import com.mongodb.client.MongoClients;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import java.time.Duration;
import java.time.Instant;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/** Explicit integration target only; accepts solely dedicated disposable loopback fixture URI. */
class StrictMongoSessionMongoIT {
    @Test void twoRealMongoClientsRoundTripExpiryAndStaleLogoutCannotRecreate()throws Exception{
        String uri=System.getenv("CAREEROS_SESSION_IT_MONGO_URI");
        if(uri==null||uri.isBlank())throw new IllegalStateException("Explicit disposable session validation URI required");
        var env=new MockEnvironment().withProperty("careeros.session-validation.enabled","true")
            .withProperty("careeros.session-validation.synthetic-ack","true")
            .withProperty("careeros.release.mode","session-validation").withProperty("server.address","127.0.0.1")
            .withProperty("server.port","18081")
            .withProperty("careeros.session-validation.accounts","session-a@example.test,session-b@example.test")
            .withProperty("spring.mongodb.uri",uri);
        env.setActiveProfiles("session-validation");SessionValidationPolicy.from(env);
        String database=new ConnectionString(uri).getDatabase();
        try(var first=MongoClients.create(uri);var second=MongoClients.create(uri)){
            var ta=new MongoTemplate(first,database);var tb=new MongoTemplate(second,database);
            var ra=new StrictMongoSessionRepository(ta,Duration.ofSeconds(5));
            var rb=new StrictMongoSessionRepository(tb,Duration.ofSeconds(5));
            // No cleanup or overwrite of an existing collection; the integration fixture DB must be new.
            var collection=ta.getCollection(StrictMongoSessionRepository.COLLECTION);
            if(collection.countDocuments()!=0)throw new IllegalStateException("Integration test requires an empty disposable fixture collection");
            ra.ensureIndexes();rb.ensureIndexes();
            var s=ra.createSession();String id=s.getId();String csrf=UUID.randomUUID().toString();
            s.setAttribute(StrictSessionCodec.CONTEXT,new SecurityContextImpl(UsernamePasswordAuthenticationToken.authenticated(
                SessionValidationPolicy.ACCOUNT_A,null,List.of(new SimpleGrantedAuthority("ROLE_STUDENT")))));
            s.setAttribute(StrictSessionCodec.ACCOUNT,"fixture-account");
            s.setAttribute(StrictSessionCodec.VERSION,0L);s.setAttribute(StrictSessionCodec.ISSUED,System.currentTimeMillis());
            s.setAttribute(StrictSessionCodec.CSRF,new DefaultCsrfToken("X-CSRF-TOKEN","_csrf",csrf));
            ra.save(s);
            var remote=rb.findById(id);assertNotNull(remote);
            assertEquals(0L,(Long)remote.getAttribute(StrictSessionCodec.VERSION));
            assertEquals(csrf,((DefaultCsrfToken)remote.getAttribute(StrictSessionCodec.CSRF)).getToken());
            assertEquals(SessionValidationPolicy.ACCOUNT_A,((SecurityContextImpl)remote.getAttribute(StrictSessionCodec.CONTEXT)).getAuthentication().getPrincipal());
            Document doc=collection.find().first();assertNotNull(doc);
            assertEquals(StrictSessionCodec.hashId(id),doc.getString("_id"));assertFalse(doc.toJson().contains(id));
            var same=ra.findById(id);assertNotNull(same);ra.save(same);rb.save(remote);assertNotNull(ra.findById(id));
            var stale=rb.findById(id);assertNotNull(stale);
            var changed=ra.findById(id);changed.setAttribute(StrictSessionCodec.CSRF,new DefaultCsrfToken("X-CSRF-TOKEN","_csrf",UUID.randomUUID().toString()));ra.save(changed);
            assertThrows(ConcurrentModificationException.class,()->rb.save(stale));
            var later=rb.findById(id);assertNotNull(later);ra.deleteById(id);
            assertThrows(ConcurrentModificationException.class,()->rb.save(later));assertNull(rb.findById(id));
            assertEquals(0,collection.countDocuments());
            var expires=ra.createSession();ra.save(expires);Thread.sleep(5500);
            assertNull(rb.findById(expires.getId())); // authorization expiry checked even before Mongo TTL sweep
        }
    }
}

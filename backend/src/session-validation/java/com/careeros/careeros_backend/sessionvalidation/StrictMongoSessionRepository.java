package com.careeros.careeros_backend.sessionvalidation;

import com.mongodb.MongoException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.ReplaceOptions;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.ConcurrentModificationException;
import java.util.Date;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.session.MapSession;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;

/** Experimental validation-only repository. Not auto-configured or a production release. */
public final class StrictMongoSessionRepository implements SessionRepository<StrictMongoSessionRepository.StoredSession> {
    public static final String COLLECTION="careeros_session_validation";
    private static final String TTL_INDEX="careeros_session_validation_expiry";
    private static final Duration DEFAULT_IDLE=Duration.ofMinutes(20);
    private final Store store;
    private final Clock clock;
    private final Duration idle;
    private final SecureRandom random=new SecureRandom();

    public StrictMongoSessionRepository(MongoOperations mongo){this(mongo,DEFAULT_IDLE);}
    public StrictMongoSessionRepository(MongoOperations mongo,Duration idle){this(new MongoStore(mongo.getCollection(COLLECTION)),Clock.systemUTC(),idle);}
    StrictMongoSessionRepository(Store store,Clock clock){this(store,clock,DEFAULT_IDLE);}
    StrictMongoSessionRepository(Store store,Clock clock,Duration idle){
        this.store=Objects.requireNonNull(store);this.clock=Objects.requireNonNull(clock);
        if(!validIdle(idle))throw new IllegalArgumentException("Validation inactivity interval must be 5–1200 seconds");
        this.idle=idle;
    }
    private static boolean validIdle(Duration value){
        return value!=null&&value.getNano()==0&&value.compareTo(Duration.ofSeconds(5))>=0&&value.compareTo(DEFAULT_IDLE)<=0;
    }

    /** Explicit validation-mode startup: create and verify TTL; failure denies startup. */
    public void ensureIndexes(){store.ensureIndexes();}

    @Override public StoredSession createSession(){
        MapSession s=new MapSession(newId());
        Instant now=clock.instant();s.setCreationTime(now);s.setLastAccessedTime(now);s.setMaxInactiveInterval(idle);
        return new StoredSession(s,0);
    }

    @Override public StoredSession findById(String id){
        if(!StrictSessionCodec.validId(id))return null;
        Document d=store.find(StrictSessionCodec.hashId(id));
        if(d==null)return null;
        try{
            MapSession session=StrictSessionCodec.decode(id,d,clock.instant());
            if(!idle.equals(session.getMaxInactiveInterval()))return null;
            return new StoredSession(session,d.getLong("revision"));
        }
        catch(RuntimeException malformedOrExpired){return null;} // No session payload or parser error is logged.
    }

    @Override public void save(StoredSession s){
        if(s.invalid||!idle.equals(s.getMaxInactiveInterval()))throw conflict();
        for(int attempt=0;attempt<3;attempt++){
            Instant now=clock.instant();
            if(s.revision==Long.MAX_VALUE){s.invalid=true;throw conflict();}
            long next=s.revision+1;
            Document d=StrictSessionCodec.encode(s,next,now);
            if(s.revision==0){
                // First save of a newly generated ID only. Existing snapshots NEVER take this path.
                try{store.insert(d);}catch(RuntimeException error){s.invalid=true;throw error;}
                s.revision=next;return;
            }
            // Explicitly no upsert: a deleted/expired/moved/revoked session cannot resurrect.
            if(store.replace(d,s.revision,now)){s.revision=next;return;}
            // Spring Session commits read-loaded sessions too. Reconcile only identical security state
            // (e.g. parallel page GETs), never overwrite a changed CSRF/authentication state.
            Document latest=store.find(d.getString("_id"));
            MapSession observed;
            try{
                if(latest==null||latest.getLong("revision")<=s.revision
                    ||!Objects.equals(latest.get("authentication"),d.get("authentication"))
                    ||!Objects.equals(latest.get("csrf"),d.get("csrf"))
                    ||!Objects.equals(latest.get("createdAt"),d.get("createdAt"))
                    ||!Objects.equals(latest.get("idleSeconds"),d.get("idleSeconds")))throw conflict();
                observed=StrictSessionCodec.decode(s.getId(),latest,now);
            }catch(RuntimeException changed){s.invalid=true;throw conflict();}
            s.revision=latest.getLong("revision");
            if(!observed.getLastAccessedTime().isBefore(s.getLastAccessedTime())){
                // Monotonic access: latest commit already covers this request. No write/upsert.
                s.setLastAccessedTime(observed.getLastAccessedTime());return;
            }
            // This request had later access: retry the same CAS against the newest revision.
        }
        s.invalid=true;throw conflict();
    }

    @Override public void deleteById(String id){
        if(StrictSessionCodec.validId(id))store.delete(StrictSessionCodec.hashId(id));
    }

    private String newId(){byte[] bytes=new byte[32];random.nextBytes(bytes);return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);}
    private static ConcurrentModificationException conflict(){return new ConcurrentModificationException("Session changed or expired; sign in again");}

    /** One request-local snapshot. AuthController invalidates then creates a fresh ID at login. */
    public final class StoredSession implements Session {
        private final MapSession delegate;
        private long revision;
        private boolean invalid;
        private StoredSession(MapSession delegate,long revision){this.delegate=delegate;this.revision=revision;}
        @Override public String getId(){return delegate.getId();}
        @Override public String changeSessionId(){
            if(invalid)throw conflict();
            // The supported authentication path invalidates the old session before creating a new one.
            // Fail closed on alternative existing-ID rotation paths rather than silently leaving an old key.
            if(revision!=0)throw new IllegalStateException("Invalidate an existing session before creating a new ID");
            delegate.setId(newId());return getId();
        }
        @Override public <T> T getAttribute(String name){return delegate.getAttribute(name);}
        @Override public Set<String> getAttributeNames(){return delegate.getAttributeNames();}
        @Override public void setAttribute(String name,Object value){delegate.setAttribute(name,value);}
        @Override public void removeAttribute(String name){delegate.removeAttribute(name);}
        @Override public Instant getCreationTime(){return delegate.getCreationTime();}
        @Override public void setLastAccessedTime(Instant value){if(value.isAfter(delegate.getLastAccessedTime()))delegate.setLastAccessedTime(value);}
        @Override public Instant getLastAccessedTime(){return delegate.getLastAccessedTime();}
        @Override public Duration getMaxInactiveInterval(){return delegate.getMaxInactiveInterval();}
        @Override public void setMaxInactiveInterval(Duration interval){
            if(!validIdle(interval)||!idle.equals(interval))
                throw new IllegalArgumentException("Unsupported inactivity interval");
            delegate.setMaxInactiveInterval(interval);
        }
        @Override public boolean isExpired(){
            Instant now=clock.instant();
            return invalid||!getLastAccessedTime().plus(getMaxInactiveInterval()).isAfter(now)
                ||!getCreationTime().plus(StrictSessionCodec.MAX_AGE).isAfter(now);
        }
    }

    interface Store {
        Document find(String key);
        void insert(Document doc);
        boolean replace(Document doc,long oldRevision,Instant now);
        void delete(String key);
        void ensureIndexes();
    }

    private static final class MongoStore implements Store {
        private final MongoCollection<Document> collection;
        private MongoStore(MongoCollection<Document> collection){this.collection=collection;}
        @Override public Document find(String key){
            try{return collection.find(Filters.eq("_id",key)).first();}
            catch(MongoException ex){throw unavailable();}
        }
        @Override public void insert(Document doc){
            try{collection.insertOne(doc);}
            catch(MongoException ex){throw unavailable();}
        }
        @Override public boolean replace(Document doc,long oldRevision,Instant now){
            try{return collection.replaceOne(Filters.and(Filters.eq("_id",doc.getString("_id")),
                    Filters.eq("revision",oldRevision),Filters.gt("expiresAt",Date.from(now))),
                    doc,new ReplaceOptions().upsert(false)).getMatchedCount()==1;}
            catch(MongoException ex){throw unavailable();}
        }
        @Override public void delete(String key){
            try{collection.deleteOne(Filters.eq("_id",key));}catch(MongoException ex){throw unavailable();}
        }
        @Override public void ensureIndexes(){
            try{
                collection.createIndex(Indexes.ascending("expiresAt"),
                    new IndexOptions().name(TTL_INDEX).expireAfter(0L,TimeUnit.SECONDS));
                boolean ok=false;
                for(Document i:collection.listIndexes()){
                    if(TTL_INDEX.equals(i.get("name"))&&new Document("expiresAt",1).equals(i.get("key"))
                        &&i.get("expireAfterSeconds") instanceof Number n&&n.doubleValue()==0
                        &&!Boolean.TRUE.equals(i.get("sparse"))&&!i.containsKey("partialFilterExpression"))ok=true;
                }
                if(!ok)throw new IllegalStateException("Session validation TTL index is missing or incompatible");
            }catch(MongoException ex){throw unavailable();}
        }
        // Never propagate driver exceptions containing a URI, document or session hash.
        private static IllegalStateException unavailable(){return new IllegalStateException("Session storage unavailable");}
    }
}

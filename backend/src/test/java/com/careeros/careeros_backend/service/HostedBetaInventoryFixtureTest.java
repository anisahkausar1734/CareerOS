package com.careeros.careeros_backend.service;
import com.mongodb.client.*;
import com.mongodb.client.model.*;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Updates.*;

/** Test-only mutation of the two fixed local disposable CI fixture DBs. Never an operator delete utility. */
@EnabledIfEnvironmentVariable(named="CAREEROS_BETA_DRILL_PHASE",matches="finalize")
class HostedBetaInventoryFixtureTest {
    static final String SOURCE="careeros_hosted_beta_fixture",RESTORE="careeros_hosted_beta_restore",A="0123456789abcdef01234567",B="0123456789abcdef01234568",EMAIL="student@fixture-college.edu";
    static final String PERIOD="fixture-mail-period";
    static final ObjectId AID=new ObjectId(A),BID=new ObjectId(B);
    static Bson pending(){return and(eq("_id",AID),eq("role","STUDENT"),eq("ownershipSchema",1),eq("betaPrivacyVersion","beta-v1"),eq("isActive",false),eq("deletionPending",true),eq("authVersion",3L),eq("email",EMAIL));}
    static Map<?,?> inventory(MongoDatabase db,String expected,long version){return HostedBetaInventoryDriver.inspect(db,expected,A,version,true);}
    static void refusal(String code,Runnable call){var e=assertThrows(IllegalStateException.class,call::run);assertEquals("BETA_CLEANUP_REFUSED:"+code,e.getMessage());System.out.println("PASS refusal: "+code);}
    static void exactDelete(MongoDatabase db){
        assertTrue(Set.of(SOURCE,RESTORE).contains(db.getName()));var plan=inventory(db,db.getName(),3);assertEquals(true,plan.get("manualDeletionEligible"));
        assertEquals(1,db.getCollection("users").countDocuments(pending()));
        Map<?,?> counts=(Map<?,?>)plan.get("deleteCounts");
        for(String name:List.of("account_tokens","local_roadmap_completions","student_profiles")){
            String key=name.equals("account_tokens")?"accountId":"ownerAccountId";var c=db.getCollection(name);Bson filter=and(eq("email",EMAIL),eq(key,A));
            assertEquals(0,c.countDocuments(and(or(eq("email",EMAIL),eq(key,A)),nor(filter))));
            long n=((Number)counts.get(name)).longValue();assertEquals(name.equals("account_tokens")?0L:1L,n);assertEquals(n,c.countDocuments(filter));
            var result=c.deleteMany(filter);assertTrue(result.wasAcknowledged());assertEquals(n,result.getDeletedCount());assertEquals(0,c.countDocuments(filter));
        }
        var result=db.getCollection("users").deleteOne(pending());assertTrue(result.wasAcknowledged());assertEquals(1,result.getDeletedCount());
        assertEquals(1,db.getCollection("users").countDocuments());assertEquals(1,db.getCollection("users").countDocuments(and(eq("_id",BID),eq("isActive",true))));
        for(String name:List.of("student_profiles","local_roadmap_completions")){assertEquals(1,db.getCollection(name).countDocuments(eq("ownerAccountId",B)));assertEquals(0,db.getCollection(name).countDocuments(eq("ownerAccountId",A)));}
        assertEquals(2,db.getCollection("beta_invitation_claims").countDocuments());assertEquals(6L,((Number)db.getCollection("auth_rate_windows").find(eq("_id",PERIOD)).first().get("count")).longValue());
        System.out.println("PASS exact withdrawn owner removed; other owner, claims and monotonic quota retained");
    }
    @Test void realDriverInventoryAndDeletion(){
        assertEquals("true",System.getenv("GITHUB_ACTIONS"));assertEquals("refs/heads/validation-beta-data",System.getenv("GITHUB_REF"));assertEquals("anisahkausar1734/CareerOS",System.getenv("GITHUB_REPOSITORY"));
        String port=System.getenv("CAREEROS_BETA_DRILL_PORT");assertNotNull(port);assertTrue(port.matches("[0-9]{5}"));assertTrue(Integer.parseInt(port)>20000&&Integer.parseInt(port)<65536);
        try(var client=MongoClients.create("mongodb://127.0.0.1:"+port+"/?directConnection=true&serverSelectionTimeoutMS=3000")){runFixture(client);}
    }
    static void runFixture(MongoClient client){
            var source=client.getDatabase(SOURCE);var restore=client.getDatabase(RESTORE);
            assertEquals(2,source.getCollection("users").countDocuments());assertEquals(2,restore.getCollection("users").countDocuments());assertEquals(1,source.getCollection("users").countDocuments(pending()));
            refusal("TARGET_CONFIG",()->inventory(restore,SOURCE,3));refusal("PENDING_ACCOUNT_MISMATCH",()->inventory(source,SOURCE,2));
            source.createCollection("unreviewed_fixture");refusal("UNKNOWN_COLLECTION",()->inventory(source,SOURCE,3));source.getCollection("unreviewed_fixture").drop();
            var roads=source.getCollection("local_roadmap_completions");roads.insertOne(new Document("_id","unbound").append("email","nobody@example.test").append("ownerAccountId",A));refusal("UNBOUND_OR_MISMATCHED_ROW",()->inventory(source,SOURCE,3));assertEquals(1,roads.deleteOne(eq("_id","unbound")).getDeletedCount());
            assertEquals(false,HostedBetaInventoryDriver.inspect(source,SOURCE,A,3,false).get("manualDeletionEligible"));
            assertEquals(1,source.getCollection("auth_rate_windows").updateOne(and(eq("_id",PERIOD),eq("count",5L)),inc("count",1L)).getModifiedCount());
            var claims=source.getCollection("beta_invitation_claims").find().into(new ArrayList<>());assertEquals(2,claims.size());exactDelete(source);
            // Restore remains entirely closed. Independent source evidence is authoritative.
            assertEquals(1,restore.getCollection("users").updateOne(and(eq("_id",AID),eq("authVersion",2L),eq("isActive",true)),combine(set("isActive",false),set("deletionPending",true),inc("authVersion",1L))).getModifiedCount());
            assertEquals(2,restore.getCollection("account_tokens").countDocuments());var tokens=restore.getCollection("account_tokens").deleteMany(new Document());assertTrue(tokens.wasAcknowledged());assertEquals(2,tokens.getDeletedCount());
            assertEquals(1,restore.getCollection("auth_rate_windows").updateOne(and(eq("_id",PERIOD),eq("count",5L)),set("count",6L)).getModifiedCount());
            assertEquals(new HashSet<>(claims),new HashSet<>(restore.getCollection("beta_invitation_claims").find().into(new ArrayList<>())));exactDelete(restore);
            System.out.println("PASS actual Java-driver read-only inventory, rejection tests, scoped deletion and closed restore reconciliation");
    }
}

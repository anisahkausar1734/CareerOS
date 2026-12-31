package com.careeros.careeros_backend.service;
import com.mongodb.client.*;
import com.mongodb.client.model.CountOptions;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class HostedBetaInventoryDriverTest {
 static final String DB="careeros_hosted_beta_fixture",A="0123456789abcdef01234567",B="0123456789abcdef01234568";
 @SuppressWarnings("unchecked") static MongoCursor<Document> cursor(List<Document> docs){var cursor=(MongoCursor<Document>)mock(MongoCursor.class);var iter=docs.iterator();when(cursor.hasNext()).thenAnswer(x->iter.hasNext());when(cursor.next()).thenAnswer(x->iter.next());return cursor;}
 static Document user(String id,String email,boolean active,long version){var at=Date.from(Instant.parse("2026-12-30T09:00:00Z"));return new Document("_id",new ObjectId(id)).append("email",email).append("role","STUDENT").append("ownershipSchema",1).append("authVersion",version).append("isActive",active).append("deletionPending",!active).append("betaPrivacyVersion","beta-v1").append("betaAdultAcceptedAt",at).append("betaConsentAt",at).append("password","NEVER_PRINT");}
 @SuppressWarnings("unchecked") MongoDatabase fixture(boolean unknown,boolean mismatch){
  var db=mock(MongoDatabase.class);when(db.getName()).thenReturn(DB);var names=new LinkedHashMap<String,List<Document>>();names.put("users",List.of(user(A,"a@example.test",false,3),user(B,"b@example.test",true,2)));names.put("student_profiles",List.of(new Document("_id","a").append("email",mismatch?"foreign@example.test":"a@example.test").append("ownerAccountId",A),new Document("_id","b").append("email","b@example.test").append("ownerAccountId",B)));names.put("local_roadmap_completions",List.of());names.put("account_tokens",List.of());names.put("beta_invitation_claims",List.of(new Document("_id","dummy")));names.put("auth_rate_windows",List.of());if(unknown)names.put("unreviewed",List.of());
  var list=(ListCollectionsIterable<Document>)mock(ListCollectionsIterable.class);when(db.listCollections()).thenReturn(list);when(list.batchSize(20)).thenReturn(list);when(list.iterator()).thenAnswer(x->cursor(names.keySet().stream().map(n->new Document("name",n).append("type","collection")).toList()));
  names.forEach((name,docs)->{var c=(MongoCollection<Document>)mock(MongoCollection.class);when(db.getCollection(name)).thenReturn(c);when(c.countDocuments(any(Bson.class),any(CountOptions.class))).thenReturn((long)docs.size());var f=(FindIterable<Document>)mock(FindIterable.class);when(c.find()).thenReturn(f);when(f.projection(any(Bson.class))).thenReturn(f);when(f.limit(anyInt())).thenReturn(f);when(f.batchSize(anyInt())).thenReturn(f);when(f.iterator()).thenAnswer(x->cursor(docs));});return db;
 }
 @Test void actualNodeBridgeFromDriverProjection(){var plan=HostedBetaInventoryDriver.inspect(fixture(false,false),DB,A,3,true);assertEquals(true,plan.get("manualDeletionEligible"));assertFalse(plan.toString().contains("NEVER_PRINT"));assertFalse(plan.toString().contains("example.test"));assertEquals(1,((Number)((Map<?,?>)plan.get("deleteCounts")).get("student_profiles")).intValue());}
 @Test void actualNodeBridgeRefusals(){assertEquals("BETA_CLEANUP_REFUSED:PENDING_ACCOUNT_MISMATCH",assertThrows(IllegalStateException.class,()->HostedBetaInventoryDriver.inspect(fixture(false,false),DB,A,2,true)).getMessage());assertEquals("BETA_CLEANUP_REFUSED:UNKNOWN_COLLECTION",assertThrows(IllegalStateException.class,()->HostedBetaInventoryDriver.inspect(fixture(true,false),DB,A,3,true)).getMessage());assertEquals("BETA_CLEANUP_REFUSED:UNBOUND_OR_MISMATCHED_ROW",assertThrows(IllegalStateException.class,()->HostedBetaInventoryDriver.inspect(fixture(false,true),DB,A,3,true)).getMessage());assertEquals("BETA_CLEANUP_REFUSED:TARGET_CONFIG",assertThrows(IllegalStateException.class,()->HostedBetaInventoryDriver.inspect(fixture(false,false),"careeros_staging",A,3,true)).getMessage());}
}

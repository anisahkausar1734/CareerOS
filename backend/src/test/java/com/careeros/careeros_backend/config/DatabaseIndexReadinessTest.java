package com.careeros.careeros_backend.config;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.Map;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import org.springframework.data.mongodb.core.MongoTemplate;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.ListIndexesIterable;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import java.util.concurrent.TimeUnit;

class DatabaseIndexReadinessTest {
    private static Document unique(String field){return new Document("key",new Document(field,1)).append("unique",true);}
    private static Document ttl(String field){return new Document("key",new Document(field,1)).append("expireAfterSeconds",0L);}
    private static Map<String,List<Document>> valid(){
        Map<String,List<Document>> m=new LinkedHashMap<>();
        m.put("users",List.of(unique("email")));m.put("student_profiles",List.of(unique("email")));
        m.put("resumes",List.of(unique("email")));m.put("skill_gap_analysis",List.of(unique("email")));
        m.put("account_tokens",List.of(unique("digest"),ttl("expiresAt")));
        m.put("auth_rate_windows",List.of(ttl("expiresAt")));
        return m;
    }
    @Test void actualMetadataMustIncludeEveryRequiredIndexAndOnlyReadsCollectionOnce(){
        var metadata=valid();AtomicInteger calls=new AtomicInteger();
        assertTrue(DatabaseIndexReadiness.missing(collection->{calls.incrementAndGet();return metadata.get(collection);}).isEmpty());
        assertEquals(6,calls.get());
    }
    @Test void partialSparseWrongFieldWrongTtlAndNonuniqueIndexesCannotPass(){
        var metadata=valid();
        metadata.put("users",List.of(unique("email").append("partialFilterExpression",new Document("email",new Document("$exists",true)))));
        metadata.put("student_profiles",List.of(unique("email").append("sparse",true)));
        metadata.put("resumes",List.of(new Document("key",new Document("email",1).append("other",1)).append("unique",true)));
        metadata.put("skill_gap_analysis",List.of(new Document("key",new Document("email",1))));
        metadata.put("auth_rate_windows",List.of(new Document("key",new Document("expiresAt",1)).append("expireAfterSeconds",3600)));
        metadata.put("account_tokens",List.of(unique("wrong"),ttl("wrong")));
        var failed=DatabaseIndexReadiness.missing(metadata::get);
        assertEquals(7,failed.size());
        assertTrue(failed.contains("account_tokens.digest:unique"));assertTrue(failed.contains("auth_rate_windows.expiresAt:ttl-zero"));
    }
    @Test void explicitBoundedTimeoutsAreRequiredAndNeverRevealUri(){
        String base="mongodb+srv://synthetic:fictional@example.mongodb.net/careeros_hosted_synthetic_test?";
        assertDoesNotThrow(()->DatabaseIndexReadiness.validateTimeouts(base+"serverSelectionTimeoutMS=5000&connectTimeoutMS=5000&socketTimeoutMS=5000"));
        for(String suffix:List.of("serverSelectionTimeoutMS=5000","serverSelectionTimeoutMS=5000&connectTimeoutMS=5000&socketTimeoutMS=0","serverSelectionTimeoutMS=5000&connectTimeoutMS=5000&socketTimeoutMS=5000&socketTimeoutMS=0")){
            var ex=assertThrows(IllegalStateException.class,()->DatabaseIndexReadiness.validateTimeouts(base+suffix));
            assertFalse(ex.getMessage().contains("fictional"));
        }
    }
    @Test void actualStartupRunnerIsDefaultOffAndOptInFailsClosed()throws Exception{
        var mongo=mock(MongoTemplate.class);
        try(var ctx=new AnnotationConfigApplicationContext()){
            ctx.register(DatabaseIndexReadiness.class);ctx.registerBean(MongoTemplate.class,()->mongo);
            ctx.refresh();assertTrue(ctx.getBeansOfType(ApplicationRunner.class).isEmpty());verify(mongo,never()).getCollection(anyString());
        }
        var env=new MockEnvironment().withProperty("spring.mongodb.uri","mongodb://127.0.0.1:27017/careeros_fixture?serverSelectionTimeoutMS=5000&connectTimeoutMS=5000&socketTimeoutMS=5000");
        var collection=mock(MongoCollection.class);var indexes=mock(ListIndexesIterable.class);
        when(mongo.getCollection(anyString())).thenReturn(collection);
        when(collection.listIndexes()).thenReturn(indexes);when(indexes.maxTime(5,TimeUnit.SECONDS)).thenReturn(indexes);
        when(indexes.into(any())).thenAnswer(i->i.getArgument(0)); // missing all indexes
        var runner=new DatabaseIndexReadiness().verifyEssentialIndexes(mongo,env);
        var ex=assertThrows(IllegalStateException.class,()->runner.run(new DefaultApplicationArguments()));
        assertTrue(ex.getMessage().startsWith("CAREEROS_DB_PREFLIGHT_FAILED"));
        verify(mongo,times(6)).getCollection(anyString());
    }
    @Test void noDatabaseContentOrUnexpectedIndexNamesAreReported(){
        var failed=DatabaseIndexReadiness.missing(collection->new ArrayList<>(List.of(new Document("name","sensitive example").append("key",new Document("wrong",1)))));
        assertEquals(7,failed.size());assertFalse(failed.toString().contains("sensitive"));
    }
}

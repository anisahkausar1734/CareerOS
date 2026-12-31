package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Project;
import com.careeros.careeros_backend.security.OwnerScope;
import com.mongodb.client.result.UpdateResult;
import java.util.*;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FullInviteCreationBudgetTest {
    static final String C=FullInviteCreationBudget.COLLECTION,R=FullInviteCreationBudget.PROJECTS;
    static final OwnerScope.Identity OWNER=new OwnerScope.Identity("fixture@example.test","owner",0,false);
    Document row(long count){return new Document("_id","beta-create:projects:owner").append("email",OWNER.email()).append("ownerAccountId",OWNER.accountId()).append("resource",R).append("count",count);}
    @Test void configuredFullModeNeverFallsBackAfterExpiryOrToLegacyOwner(){
        CentralAiPolicy policy=mock(CentralAiPolicy.class);
        assertFalse(FullInviteCreationBudget.active(policy,OWNER)); // existing local/closed
        when(policy.fullInviteConfigured()).thenReturn(true);
        assertThrows(ResponseStatusException.class,()->FullInviteCreationBudget.active(policy,OWNER));
        when(policy.fullInviteFor(OWNER.email())).thenReturn(true);
        assertTrue(FullInviteCreationBudget.active(policy,OWNER));
        assertThrows(ResponseStatusException.class,()->FullInviteCreationBudget.active(policy,new OwnerScope.Identity(OWNER.email(),OWNER.accountId(),0,true)));
    }
    @Test void freshOwnerInitializesOnceAndAtomicAttemptsCannotBeRefunded(){
        MongoTemplate mongo=mock(MongoTemplate.class);
        Document r=row(0);
        when(mongo.findOne(any(Query.class),eq(Document.class),eq(C))).thenReturn(null,r,r);
        when(mongo.insert(any(Document.class),eq(C))).thenAnswer(i->{assertEquals(row(0),i.<Document>getArgument(0));return r;});
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq(C))).thenAnswer(i->{
            var q=i.<Query>getArgument(0).getQueryObject();assertEquals("beta-create:projects:owner",q.get("_id"));assertEquals(OWNER.email(),q.get("email"));assertEquals(OWNER.accountId(),q.get("ownerAccountId"));assertEquals(R,q.get("resource"));
            assertEquals(50L,((Document)q.get("count")).get("$lt"));assertEquals(1L,((Document)i.<Update>getArgument(1).getUpdateObject().get("$inc")).get("count"));
            r.put("count",((Number)r.get("count")).longValue()+1);return UpdateResult.acknowledged(1,1L,null);
        });
        FullInviteCreationBudget.reserve(mongo,OWNER,R,0);
        FullInviteCreationBudget.reserve(mongo,OWNER,R,0); // removed project does not refund
        assertEquals(2L,r.get("count"));verify(mongo,times(1)).insert(any(Document.class),eq(C));
    }
    @Test void missingForExistingRowsMismatchedOwnerReducedOrExhaustedNeverInitializesOrCharges(){
        MongoTemplate mongo=mock(MongoTemplate.class);
        for(Document bad:new Document[]{null,row(1),row(10).append("ownerAccountId","other"),row(10).append("count","10")}){
            when(mongo.findOne(any(Query.class),eq(Document.class),eq(C))).thenReturn(bad);
            assertEquals(503,assertThrows(ResponseStatusException.class,()->FullInviteCreationBudget.reserve(mongo,OWNER,R,2)).getStatusCode().value());
        }
        when(mongo.findOne(any(Query.class),eq(Document.class),eq(C))).thenReturn(row(50));
        assertEquals(429,assertThrows(ResponseStatusException.class,()->FullInviteCreationBudget.reserve(mongo,OWNER,R,0)).getStatusCode().value());
        verify(mongo,never()).insert(any(Document.class),eq(C));
        verify(mongo,never()).updateFirst(any(Query.class),any(Update.class),eq(Document.class),eq(C));
    }
    @Test void databaseQueryBoundedAndOverflowFailsClosed(){
        MongoTemplate mongo=mock(MongoTemplate.class);
        when(mongo.find(any(Query.class),eq(Project.class))).thenAnswer(i->{
            Query q=i.getArgument(0);assertEquals(51,q.getLimit());assertEquals(OWNER.email(),q.getQueryObject().get("email"));assertEquals(OWNER.accountId(),q.getQueryObject().get("ownerAccountId"));
            return Collections.nCopies(51,new Project());
        });
        assertEquals(503,assertThrows(ResponseStatusException.class,()->FullInviteCreationBudget.boundedList(mongo,OWNER,Project.class,R)).getStatusCode().value());
        assertEquals(100,FullInviteCreationBudget.limit(FullInviteCreationBudget.APPLICATIONS));
    }
}

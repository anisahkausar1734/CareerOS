package com.careeros.careeros_backend.security;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class ScopedPortfolioApplicationQueriesTest {
    private static final String EMAIL="fixture@example.test";
    @Test void newIncarnationUsesOnlyImmutableId(){
        var scope=new OwnerScope.Identity(EMAIL,"new-id",0,false);
        assertEquals(List.of("new-id"),ScopedPortfolioApplicationQueries.owners(scope));
        var match=ScopedPortfolioApplicationQueries.selected(scope,"record-1","new-id").getQueryObject();
        assertEquals("record-1",match.getString("_id"));
        assertEquals(EMAIL,match.getString("email"));
        assertEquals("new-id",match.getString("ownerAccountId"));
        assertThrows(ResponseStatusException.class,()->ScopedPortfolioApplicationQueries.selected(scope,"record-1","old-id"));
        assertThrows(ResponseStatusException.class,()->ScopedPortfolioApplicationQueries.selected(scope,"record-1",null));
    }
    @Test void legacyCompatibilityAllowsOnlyExactIdOrUnboundNotAnotherOwner(){
        var scope=new OwnerScope.Identity(EMAIL,"preexisting-id",0,true);
        assertEquals(Arrays.asList("preexisting-id",null),ScopedPortfolioApplicationQueries.owners(scope));
        var legacy=ScopedPortfolioApplicationQueries.selected(scope,"old-record",null).getQueryObject();
        assertTrue(legacy.containsKey("ownerAccountId"));
        assertNull(legacy.get("ownerAccountId"));
        assertEquals("old-record",legacy.getString("_id"));
        assertEquals(EMAIL,legacy.getString("email"));
        assertThrows(ResponseStatusException.class,()->ScopedPortfolioApplicationQueries.selected(scope,"old-record","other-id"));
    }
}

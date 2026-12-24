package com.careeros.careeros_backend.security;

import java.util.Arrays;
import java.util.List;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Exact incarnation matching for reviewed portfolio and tracker record paths. */
public final class ScopedPortfolioApplicationQueries {
    private ScopedPortfolioApplicationQueries(){}
    public static List<String> owners(OwnerScope.Identity scope){
        // Mongo $in matches missing fields when null is explicitly included.
        return scope.legacyUnboundAllowed()?Arrays.asList(scope.accountId(),null):List.of(scope.accountId());
    }
    /** Match the particular row ownership observed in the preceding scoped read.
     * Null means legacy-unbound ONLY if this account's explicit compatibility flag allows it.
     */
    public static Query selected(OwnerScope.Identity scope,String id,String observedOwnerId){
        if(id==null||!scope.canAccess(observedOwnerId))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Private record not found");
        return Query.query(Criteria.where("_id").is(id).and("email").is(scope.email()).and("ownerAccountId").is(observedOwnerId));
    }
}

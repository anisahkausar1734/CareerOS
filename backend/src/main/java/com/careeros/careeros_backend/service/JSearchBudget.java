package com.careeros.careeros_backend.service;

import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Reserve a credit before every attempt. Five UTC-day requests globally across
 * all app instances, restarts and users: at most 160 in any 32-day span.
 * Do not reset or delete these counters mid-cycle. Provider free plan must
 * independently enforce its own 200-request hard limit.
 */
@Component
public class JSearchBudget {
    private final MongoTemplate mongo;
    static final long DAILY_CAP = 5;
    private static final String COLLECTION = "jsearch_request_budget";

    public JSearchBudget(MongoTemplate mongo) { this.mongo = mongo; }

    public void reserve() {
        String day = LocalDate.now(ZoneOffset.UTC).toString();
        try {
            Query byDay = Query.query(Criteria.where("_id").is(day));
            // Id is unique. Concurrent initializers may race; fail closed.
            mongo.upsert(byDay, new Update().setOnInsert("count", 0L), COLLECTION);
            Query available = Query.query(Criteria.where("_id").is(day)
                    .and("count").lt(DAILY_CAP));
            if (mongo.updateFirst(available, new Update().inc("count", 1L),
                    Document.class, COLLECTION).getModifiedCount() != 1L) {
                throw new JSearchException(HttpStatus.TOO_MANY_REQUESTS,
                    "Today's free search budget is used. Try again tomorrow UTC.");
            }
        } catch (JSearchException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new JSearchException(HttpStatus.SERVICE_UNAVAILABLE,
                "Search budget cannot be verified. No external request was made.");
        }
    }
}

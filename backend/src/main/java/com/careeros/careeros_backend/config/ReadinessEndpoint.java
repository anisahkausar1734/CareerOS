package com.careeros.careeros_backend.config;

import jakarta.annotation.PreDestroy;
import org.bson.Document;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.concurrent.TimeUnit;

@RestController
public final class ReadinessEndpoint {
    private final OperationalReadiness readiness;
    public ReadinessEndpoint(ObjectProvider<MongoTemplate> mongo,@Value("${careeros.ops.readiness-enabled:false}") boolean enabled){
        readiness=new OperationalReadiness(enabled,()->mongo.getObject().getDb()
            .withTimeout(1500, TimeUnit.MILLISECONDS).runCommand(new Document("ping",1)));
    }
    @EventListener(ApplicationReadyEvent.class) public void started(){readiness.start();}
    @EventListener(ContextClosedEvent.class) @PreDestroy public void closed(){readiness.close();}
    @GetMapping(value="/readyz",produces=MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> ready(){
        boolean ready=readiness.ready();
        return ResponseEntity.status(ready?200:503).cacheControl(CacheControl.noStore()).body(ready?"ready":"unavailable");
    }
}

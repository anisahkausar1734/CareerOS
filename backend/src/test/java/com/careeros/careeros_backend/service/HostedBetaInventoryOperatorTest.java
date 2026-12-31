package com.careeros.careeros_backend.service;
import com.mongodb.ConnectionString;
import com.mongodb.client.MongoClients;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/** Explicit operator invocation only; never runs on an ordinary build. No write methods. */
@EnabledIfEnvironmentVariable(named="CAREEROS_BETA_INVENTORY_OPERATOR",matches="READ_ONLY_AUTHORIZED_BETA_INVENTORY")
class HostedBetaInventoryOperatorTest {
    @Test void inventory(){
        try{
            String uri=System.getenv("CAREEROS_BETA_INVENTORY_URI"),db=System.getenv("CAREEROS_BETA_EXPECTED_DB"),owner=System.getenv("CAREEROS_BETA_PENDING_OWNER"),revision=System.getenv("CAREEROS_BETA_PENDING_VERSION");
            if(uri==null||!uri.startsWith("mongodb+srv://")||db==null||!db.matches("careeros_hosted_beta_[a-z0-9_]{3,17}")||owner==null||!owner.matches("[a-f0-9]{24}")||revision==null||!revision.matches("[0-9]{1,12}"))HostedBetaInventoryDriver.refuse("TARGET_CONFIG");
            var parsed=URI.create(uri);var options=new HashMap<String,String>();
            if(parsed.getRawQuery()==null)HostedBetaInventoryDriver.refuse("TARGET_CONFIG");
            for(String item:parsed.getRawQuery().split("&",-1)){int separator=item.indexOf('=');if(separator<1)HostedBetaInventoryDriver.refuse("TARGET_CONFIG");String key=URLDecoder.decode(item.substring(0,separator),StandardCharsets.UTF_8).toLowerCase(Locale.ROOT),value=URLDecoder.decode(item.substring(separator+1),StandardCharsets.UTF_8);if(!Set.of("tls","w","retrywrites","authsource","appname","timeoutms","serverselectiontimeoutms","connecttimeoutms","sockettimeoutms","maxpoolsize","minpoolsize").contains(key)||value.isBlank()||options.putIfAbsent(key,value)!=null)HostedBetaInventoryDriver.refuse("TARGET_CONFIG");}
            if(!"true".equals(options.get("tls"))||!"5000".equals(options.get("timeoutms"))||!"5000".equals(options.get("serverselectiontimeoutms"))||!"5000".equals(options.get("connecttimeoutms"))||!"5000".equals(options.get("sockettimeoutms")))HostedBetaInventoryDriver.refuse("TARGET_CONFIG");
            var connection=new ConnectionString(uri);if(!db.equals(connection.getDatabase())||connection.getCredential()==null||Boolean.FALSE.equals(connection.getSslEnabled())||connection.getHosts().size()!=1||!connection.getHosts().get(0).matches("[a-z0-9.-]+\\.mongodb\\.net(?::[0-9]+)?"))HostedBetaInventoryDriver.refuse("TARGET_CONFIG");
            var logger=org.slf4j.LoggerFactory.getLogger("org.mongodb.driver");
            if(logger instanceof ch.qos.logback.classic.Logger log)log.setLevel(ch.qos.logback.classic.Level.OFF);
            try(var client=MongoClients.create(connection)){
                boolean quiet="APP_STOPPED_WRITERS_REVOKED_BACKUP_VERIFIED".equals(System.getenv("CAREEROS_BETA_MAINTENANCE"));
                var plan=HostedBetaInventoryDriver.inspect(client.getDatabase(db),db,owner,Long.parseLong(revision),quiet);
                System.out.println(new ObjectMapper().writeValueAsString(plan));
            }
        }catch(IllegalStateException e){if(e.getMessage()!=null&&e.getMessage().matches("BETA_CLEANUP_REFUSED:[A-Z_]+"))throw new AssertionError(e.getMessage());throw new AssertionError("BETA_CLEANUP_REFUSED:DATABASE_OR_ADAPTER");}
        catch(Exception e){throw new AssertionError("BETA_CLEANUP_REFUSED:DATABASE_OR_ADAPTER");}
    }
}

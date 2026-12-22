package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.security.AuthRateStore;
import org.junit.jupiter.api.Test;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
class BrevoMailTransportTest {
    private static final String CODE="A".repeat(43);
    @Test void exactEndpointOneAttemptAndNoProviderDataLeak(){
        List<String> budgetCalls=new ArrayList<>();AtomicInteger calls=new AtomicInteger();
        // No Mongo instance or Mockito agent required; exact rate reservations are recorded.
        var limiter=new AuthRateStore(null){
            @Override public void reserve(String key,long quota,Duration duration){
                budgetCalls.add(key+":"+quota+":"+duration.toDays());
            }
        };
        var transport=new BrevoMailTransport("sender@example.test","fictional-key",Set.of("pilot@example.test"),limiter,req->{
            calls.incrementAndGet();
            assertEquals("https://api.brevo.com/v3/smtp/email",req.uri().toString());
            assertEquals("POST",req.method());assertEquals("fictional-key",req.headers().firstValue("api-key").orElseThrow());
            return 500;
        });
        var e=assertThrows(IllegalStateException.class,()->transport.send("pilot@example.test","VERIFY",CODE));
        assertEquals("Mail delivery unavailable",e.getMessage());assertEquals(1,calls.get());
        assertEquals(List.of("mail-brevo-global-daily:20:1","mail-brevo-global-period:200:30"),budgetCalls);
        assertThrows(IllegalArgumentException.class,()->transport.send("other@example.test","VERIFY",CODE));
        assertEquals(1,calls.get());
    }
}

package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.security.AuthRateStore;
import org.junit.jupiter.api.Test;
import java.time.Duration;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.http.HttpRequest;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
class BrevoMailTransportTest {
    private static final String CODE="A".repeat(43);
    private static String body(HttpRequest request)throws IOException{
        var bytes=new ByteArrayOutputStream();var complete=new CompletableFuture<Void>();
        request.bodyPublisher().orElseThrow().subscribe(new Flow.Subscriber<ByteBuffer>(){
            public void onSubscribe(Flow.Subscription sub){sub.request(Long.MAX_VALUE);}
            public void onNext(ByteBuffer buffer){byte[] b=new byte[buffer.remaining()];buffer.get(b);bytes.writeBytes(b);}
            public void onError(Throwable t){complete.completeExceptionally(t);}
            public void onComplete(){complete.complete(null);}
        });
        try{complete.get(2,TimeUnit.SECONDS);}catch(Exception e){throw new IOException("Fixture body read failed");}
        return bytes.toString(StandardCharsets.UTF_8);
    }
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
            String payload=body(req);
            assertTrue(payload.contains("\"to\":[{"));
            assertTrue(payload.contains("\"email\":\"pilot@example.test\""));
            assertTrue(payload.contains("\"contactPixelTrackingConsent\":false"));
            assertTrue(payload.contains("\"textContent\""));assertTrue(payload.contains(CODE));
            assertFalse(payload.contains("fictional-key"));assertFalse(payload.contains("https://"));
            assertFalse(payload.contains("htmlContent"));assertFalse(payload.contains("studentId"));
            return 500;
        });
        var e=assertThrows(IllegalStateException.class,()->transport.send("pilot@example.test","VERIFY",CODE));
        assertEquals("Mail delivery unavailable",e.getMessage());assertEquals(1,calls.get());
        assertEquals(List.of("mail-brevo-global-daily:20:1","mail-brevo-global-period:200:30"),budgetCalls);
        assertThrows(IllegalArgumentException.class,()->transport.send("other@example.test","VERIFY",CODE));
        assertEquals(1,calls.get());
    }
    @Test void quotaFailureNeverContactsProvider(){
        var limiter=new AuthRateStore(null){@Override public void reserve(String k,long q,Duration d){throw new IllegalStateException("fixture exhausted");}};
        var transport=new BrevoMailTransport("sender@example.test","fictional-key",Set.of("pilot@example.test"),limiter,req->{fail("Provider must not be called");return 201;});
        assertThrows(IllegalStateException.class,()->transport.send("pilot@example.test","RESET",CODE));
    }
}

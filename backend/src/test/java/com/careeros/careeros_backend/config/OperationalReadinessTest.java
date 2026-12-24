package com.careeros.careeros_backend.config;

import org.junit.jupiter.api.Test;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;

class OperationalReadinessTest {
    @Test void disabledAndPrestartNeverSchedule(){
        var tasks=new ArrayDeque<Runnable>();
        var disabled=new OperationalReadiness(false,()->fail("probe"),System::nanoTime,tasks::add,null);
        disabled.start();assertFalse(disabled.ready());assertTrue(tasks.isEmpty());
        var enabled=new OperationalReadiness(true,()->fail("probe"),System::nanoTime,tasks::add,null);
        assertFalse(enabled.ready());assertTrue(tasks.isEmpty());
    }
    @Test void cacheRefreshOutageRecoveryAndClose(){
        var tasks=new ArrayDeque<Runnable>();var now=new AtomicLong();var fail=new AtomicBoolean();var probes=new AtomicInteger();
        var check=new OperationalReadiness(true,()->{probes.incrementAndGet();if(fail.get())throw new IllegalStateException("private detail");},now::get,tasks::add,null);
        check.start();
        for(int i=0;i<100;i++)assertFalse(check.ready());
        assertEquals(1,tasks.size());tasks.remove().run();assertTrue(check.ready());assertEquals(1,probes.get());
        now.set(Duration.ofSeconds(2).toNanos());fail.set(true);
        assertTrue(check.ready());assertEquals(1,tasks.size());tasks.remove().run();assertFalse(check.ready());
        now.set(Duration.ofSeconds(4).toNanos());fail.set(false);
        assertFalse(check.ready());tasks.remove().run();assertTrue(check.ready());
        now.set(Duration.ofSeconds(10).toNanos());assertFalse(check.ready());assertEquals(1,tasks.size());
        check.close();tasks.remove().run();assertFalse(check.ready());assertEquals(3,probes.get());
    }
}

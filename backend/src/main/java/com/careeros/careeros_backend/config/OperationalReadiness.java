package com.careeros.careeros_backend.config;

import java.time.Duration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongSupplier;

/** Demand-driven cached readiness. A public request never waits for Mongo, creates
 * a session, or queues additional work. No data, exception or endpoint identity is exposed. */
final class OperationalReadiness implements AutoCloseable {
    private static final long REFRESH=Duration.ofSeconds(2).toNanos(), MAX_AGE=Duration.ofSeconds(5).toNanos();
    private record Sample(boolean ready,long time){}
    private final boolean enabled;
    private final Runnable ping;
    private final LongSupplier clock;
    private final Executor executor;
    private final ExecutorService worker;
    private final AtomicBoolean running=new AtomicBoolean();
    private volatile boolean accepting;
    private volatile Sample sample;
    OperationalReadiness(boolean enabled,Runnable ping) {
        this(enabled,ping,System::nanoTime,enabled?Executors.newSingleThreadExecutor(r->{
            Thread t=new Thread(r,"careeros-readiness");t.setDaemon(true);return t;
        }):null);
    }
    private OperationalReadiness(boolean enabled,Runnable ping,LongSupplier clock,ExecutorService worker) {
        this(enabled,ping,clock,worker,worker);
    }
    OperationalReadiness(boolean enabled,Runnable ping,LongSupplier clock,Executor executor,ExecutorService worker){
        this.enabled=enabled;this.ping=ping;this.clock=clock;this.executor=executor;this.worker=worker;
    }
    void start(){accepting=true;}
    boolean ready(){
        if(!enabled||!accepting)return false;
        Sample before=sample;
        long now=clock.getAsLong();
        if((before==null||now-before.time()>=REFRESH)&&running.compareAndSet(false,true)){
            try{executor.execute(()->{
                boolean ok=false;
                try{if(accepting){ping.run();ok=true;}}
                catch(RuntimeException ignored){/* Never log credentials, topology or payload. */}
                finally{
                    if(accepting)sample=new Sample(ok,clock.getAsLong());
                    running.set(false);
                }
            });}catch(RejectedExecutionException ignored){running.set(false);}
        }
        Sample current=sample;
        return accepting&&current!=null&&current.ready()&&clock.getAsLong()-current.time()<MAX_AGE;
    }
    @Override public void close(){accepting=false;sample=null;if(worker!=null)worker.shutdownNow();}
}

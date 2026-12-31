package com.careeros.careeros_backend.config;
import org.springframework.core.env.Environment;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Distinct explicit provider windows for the full invited cohort. No profile
 * opens a provider automatically; stale windows close only that provider. */
final class HostedFullProviderPolicy {
    static final Set<String> PROVIDERS=Set.of("github","jsearch","groq");
    private static final Set<String> SUPPORTED=Set.of("github","jsearch","groq");
    static boolean supported(String name){return SUPPORTED.contains(name);}
    record Window(Instant startsAt,Instant expiresAt){}
    private final Map<String,Window> windows;private final Clock clock;
    private HostedFullProviderPolicy(Map<String,Window> windows,Clock clock){this.windows=Map.copyOf(windows);this.clock=clock;}
    static HostedFullProviderPolicy disabled(Clock clock){return new HostedFullProviderPolicy(Map.of(),clock);}
    static boolean requested(Environment env,String provider){return env.getProperty("careeros.full-provider."+provider+".enabled",Boolean.class,false);}
    static boolean anyRequested(Environment env){return PROVIDERS.stream().anyMatch(key->requested(env,key));}
    static HostedFullProviderPolicy from(Environment env,boolean full,Instant cohortStart,Instant cohortEnd,Clock clock){
        if(!full){if(anyRequested(env))throw invalid();return disabled(clock);}
        Map<String,Window> result=new LinkedHashMap<>();
        for(String provider:PROVIDERS){if(!requested(env,provider))continue;if(!supported(provider))throw invalid();String prefix="careeros.full-provider."+provider+".";
            for(String flag:List.of("operator-ack","fixture-verified","free-plan-ack","terms-privacy-ack","exclusive-runtime-ack","ledger-handover-ack","consent-workflow-ack"))if(!"true".equals(env.getProperty(prefix+flag)))throw invalid();
            if(provider.equals("github")&&!"true".equals(env.getProperty(prefix+"public-source-rights-ack")))throw invalid();
            Instant start,end;try{start=Instant.parse(env.getProperty(prefix+"starts-at",""));end=Instant.parse(env.getProperty(prefix+"expires-at",""));}catch(RuntimeException malformed){throw invalid();}
            Instant now=clock.instant();if(start.isBefore(cohortStart)||start.isAfter(now)||!end.isAfter(start)||end.isAfter(cohortEnd)||end.isAfter(start.plus(Duration.ofHours(1)))||!start.truncatedTo(ChronoUnit.HOURS).equals(end.minusNanos(1).truncatedTo(ChronoUnit.HOURS)))throw invalid();
            result.put(provider,new Window(start,end));
        }
        // Existing local opt-ins are still required, but never sufficient in full invite mode.
        if(result.containsKey("groq")!=env.getProperty("careeros.ai.enabled",Boolean.class,false)||result.containsKey("jsearch")!="true".equalsIgnoreCase(env.getProperty("JSEARCH_FREE_PLAN_CONFIRMED","false")))throw invalid();
        return new HostedFullProviderPolicy(result,clock);
    }
    boolean configured(String provider){return windows.containsKey(provider);}
    boolean active(String provider){Window w=windows.get(provider);Instant now=clock.instant();return w!=null&&!now.isBefore(w.startsAt())&&now.plusSeconds(70).isBefore(w.expiresAt());}
    Instant expiresAt(String provider){Window w=windows.get(provider);return w==null?Instant.EPOCH:w.expiresAt();}
    private static IllegalStateException invalid(){return new IllegalStateException("Full invite provider prerequisites missing or invalid");}
    @Override public String toString(){return "HostedFullProviderPolicy[redacted]";}
}

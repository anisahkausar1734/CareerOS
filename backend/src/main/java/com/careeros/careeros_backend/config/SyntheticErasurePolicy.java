package com.careeros.careeros_backend.config;

import com.careeros.careeros_backend.security.AccountAccess;
import java.net.URI;
import java.util.*;
import org.springframework.core.env.Environment;

/** Destructive account-erasure experiment only. The existing implementation
 * is single-process, never a distributed or real-student release. */
public record SyntheticErasurePolicy(boolean enabled) {
    private static final String PROFILE="privacy-validation";
    public static boolean fixtureEmail(String email){
        String normalized=AccountAccess.normalize(email);
        return normalized.equals(email)&&normalized.matches("[a-z0-9._+-]{1,80}@example\\.test");
    }
    private static boolean flag(Environment env,String id){return env.getProperty(id,Boolean.class,false);}
    private static IllegalStateException denied(){return new IllegalStateException("Account erasure is restricted to an acknowledged disposable, single-process synthetic privacy-validation environment");}
    public static SyntheticErasurePolicy from(Environment env){
        boolean enabled=flag(env,"careeros.privacy.single-instance-erase");
        boolean profile=Arrays.asList(env.getActiveProfiles()).contains(PROFILE);
        if(!enabled&&!profile)return new SyntheticErasurePolicy(false);
        if(!enabled||!Set.of(env.getActiveProfiles()).equals(Set.of(PROFILE))||
           !PROFILE.equals(env.getProperty("careeros.release.mode"))||
           !flag(env,"careeros.privacy.synthetic-ack")||
           !"127.0.0.1".equals(env.getProperty("server.address"))||
           flag(env,"careeros.hosted-pilot.enabled")||flag(env,"careeros.mail-validation.enabled")||
           flag(env,"careeros.session-validation.enabled")||flag(env,"careeros.production.enabled")||
           flag(env,"careeros.auth.mailpit-enabled")||
           !env.getProperty("careeros.auth.local-test-emails","").isBlank()||
           !"none".equalsIgnoreCase(env.getProperty("server.forward-headers-strategy","none")))throw denied();
        int port=env.getProperty("server.port",Integer.class,0);
        if(port<1024||port>65535||port==8080||port==27017)throw denied();
        String uri=env.getProperty("spring.mongodb.uri"),legacy=env.getProperty("spring.data.mongodb.uri");
        if(uri!=null&&legacy!=null&&!uri.equals(legacy))throw denied();
        for(String prefix:List.of("spring.mongodb.","spring.data.mongodb."))
            for(String suffix:List.of("database","host","port","username","password","authentication-database"))
                if(env.getProperty(prefix+suffix)!=null)throw denied();
        requireDisposableUri(uri!=null?uri:legacy);
        return new SyntheticErasurePolicy(true);
    }
    /** Used by the opt-in integration test, not an invitation to connect a staging database. */
    public static void requireDisposableUri(String value){
        try{
            URI uri=URI.create(value==null?"":value);
            if(!"mongodb".equals(uri.getScheme())||!"127.0.0.1".equals(uri.getHost())||
               uri.getPort()<1024||uri.getPort()>65535||uri.getPort()==27017||uri.getPort()==8080||
               uri.getRawUserInfo()!=null||uri.getRawFragment()!=null||
               uri.getRawPath()==null||!uri.getRawPath().matches("/careeros_privacy_validation_[a-z0-9_]{8,40}")||
               !"serverSelectionTimeoutMS=2000&connectTimeoutMS=2000&socketTimeoutMS=2000".equals(uri.getRawQuery()))throw denied();
        }catch(RuntimeException ignored){throw denied();}
    }
}

package com.careeros.careeros_backend.config;

import com.careeros.careeros_backend.security.AccountAccess;
import org.springframework.core.env.Environment;
import org.springframework.util.ClassUtils;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Experimental local session durability validation, never a production profile. */
public record SessionValidationPolicy(boolean enabled,Set<String> accounts,int idleSeconds,boolean seed) {
    public static final String ACCOUNT_A="session-a@example.test", ACCOUNT_B="session-b@example.test";
    public static final Set<String> FIXTURE_ACCOUNTS=Set.of(ACCOUNT_A,ACCOUNT_B);
    public SessionValidationPolicy {accounts=Set.copyOf(accounts);}
    public boolean permitsAddress(String email){return !enabled||accounts.contains(AccountAccess.normalize(email));}
    private static boolean flag(Environment env,String name){return env.getProperty(name,Boolean.class,false);}
    private static IllegalStateException denied(){return new IllegalStateException("Closed session validation prerequisites missing or invalid");}
    public static SessionValidationPolicy from(Environment env){
        boolean enabled=flag(env,"careeros.session-validation.enabled");
        boolean active=Arrays.asList(env.getActiveProfiles()).contains("session-validation");
        boolean seed=flag(env,"careeros.session-validation.seed");
        if(!enabled&&!active&&!seed)return new SessionValidationPolicy(false,Set.of(),1200,false);
        if(!enabled||!active||!flag(env,"careeros.session-validation.synthetic-ack")||
                !Arrays.equals(env.getActiveProfiles(),new String[]{"session-validation"})||
                !"session-validation".equals(env.getProperty("careeros.release.mode",""))||
                !"127.0.0.1".equals(env.getProperty("server.address",""))||
                flag(env,"careeros.hosted-pilot.enabled")||flag(env,"careeros.mail-validation.enabled")||
                flag(env,"careeros.auth.mailpit-enabled")||flag(env,"careeros.auth.allow-unverified-local")||
                flag(env,"careeros.privacy.single-instance-erase")||flag(env,"careeros.production.enabled")||
                !"none".equalsIgnoreCase(env.getProperty("server.forward-headers-strategy","none"))||
                !"none".equalsIgnoreCase(env.getProperty("server.request.header.forwarded.strategy","none"))||
                flag(env,"server.servlet.session.cookie.secure"))throw denied();
        int port=env.getProperty("server.port",Integer.class,0);
        if(port<1024||port>65535||port==8080||port==27017)throw denied();
        int idle=env.getProperty("careeros.session-validation.idle-seconds",Integer.class,1200);
        if(idle<5||idle>1200)throw denied();
        Set<String> accounts=new HashSet<>();
        for(String email:env.getProperty("careeros.session-validation.accounts","").split(",",-1))
            if(!accounts.add(AccountAccess.normalize(email)))throw denied();
        if(!accounts.equals(FIXTURE_ACCOUNTS))throw denied();
        validateDatabase(env);
        return new SessionValidationPolicy(true,accounts,idle,seed);
    }
    public static void requireValidationBuild(){
        if(!ClassUtils.isPresent("com.careeros.careeros_backend.sessionvalidation.SessionValidationConfiguration",SessionValidationPolicy.class.getClassLoader()))
            throw new IllegalStateException("Session validation requires the isolated Maven -Psession-validation build; no in-memory fallback");
    }
    private static void validateDatabase(Environment env){
        String current=env.getProperty("spring.mongodb.uri"),legacy=env.getProperty("spring.data.mongodb.uri");
        if(current!=null&&legacy!=null&&!current.equals(legacy))throw denied();
        for(String prefix:List.of("spring.mongodb.","spring.data.mongodb."))
            for(String suffix:List.of("database","host","port","username","password","authentication-database"))
                if(env.getProperty(prefix+suffix)!=null)throw denied();
        try{
            URI uri=URI.create(current!=null?current:legacy!=null?legacy:"");
            if(!"mongodb".equals(uri.getScheme())||!"127.0.0.1".equals(uri.getHost())||
                    uri.getPort()<1024||uri.getPort()>65535||uri.getPort()==27017||uri.getPort()==8080||
                    uri.getRawUserInfo()!=null||uri.getRawFragment()!=null||
                    uri.getRawPath()==null||!uri.getRawPath().matches("/careeros_session_validation_[a-z0-9_]{8,40}"))throw denied();
            Set<String> required=new HashSet<>(Set.of("serverselectiontimeoutms","connecttimeoutms","sockettimeoutms"));
            if(uri.getRawQuery()==null)throw denied();
            for(String item:uri.getRawQuery().split("&",-1)){
                int pos=item.indexOf('=');if(pos<=0)throw denied();
                String name=URLDecoder.decode(item.substring(0,pos),StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
                int duration=Integer.parseInt(URLDecoder.decode(item.substring(pos+1),StandardCharsets.UTF_8));
                if(!required.remove(name)||duration<100||duration>10000)throw denied();
            }
            if(!required.isEmpty())throw denied();
        }catch(RuntimeException ignored){throw new IllegalStateException("Session validation requires a fresh dedicated loopback-only disposable Mongo database with bounded timeouts");}
    }
}

package com.careeros.careeros_backend.config;

import com.careeros.careeros_backend.security.AccountAccess;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.core.env.Environment;

/** Closed, local transactional-email validation only. No production account enrolment. */
public record MailValidationPolicy(boolean enabled, Set<String> recipients) {
    public MailValidationPolicy { recipients=Set.copyOf(recipients); }
    @Override public String toString(){return "MailValidationPolicy[redacted]";}
    public boolean permitsAddress(String email){return !enabled||recipients.contains(AccountAccess.normalize(email));}
    private static boolean flag(Environment env,String suffix){return env.getProperty(suffix,Boolean.class,false);}
    public static MailValidationPolicy from(Environment env){
        boolean enabled=flag(env,"careeros.mail-validation.enabled");
        HostedValidationPolicy validation=HostedValidationPolicy.from(env);
        boolean profile=Arrays.asList(env.getActiveProfiles()).contains("mail-validation")||validation.mail();
        if(!enabled&&!profile)return new MailValidationPolicy(false,Set.of());
        if(!enabled||!profile||
                (!validation.mail()&&(Arrays.asList(env.getActiveProfiles()).contains("hosted-pilot")||flag(env,"careeros.hosted-pilot.enabled")))||flag(env,"careeros.auth.mailpit-enabled")||
                flag(env,"careeros.auth.allow-unverified-local")||flag(env,"careeros.privacy.single-instance-erase")||
                !(validation.mail()?Set.of("0.0.0.0"):Set.of("127.0.0.1","localhost","::1")).contains(env.getProperty("server.address","127.0.0.1"))||
                !"none".equalsIgnoreCase(env.getProperty("server.forward-headers-strategy","none"))||
                !"none".equalsIgnoreCase(env.getProperty("server.request.header.forwarded.strategy","none"))||
                !flag(env,"careeros.mail-validation.controlled-recipient-ack")||
                !flag(env,"careeros.mail-validation.verified-sender-ack")||
                !flag(env,"careeros.mail-validation.free-plan-ack")||
                !flag(env,"careeros.mail-validation.privacy-settings-ack"))
            throw invalid();
        String sender=AccountAccess.normalize(env.getProperty("careeros.mail-validation.sender"));
        String key=env.getProperty("careeros.mail-validation.api-key","");
        Set<String> recipients=new HashSet<>();
        for(String raw:env.getProperty("careeros.mail-validation.recipients","").split(",",-1)){
            String email=AccountAccess.normalize(raw);
            if(!actualEmail(email)||!recipients.add(email))throw invalid();
        }
        if(!actualEmail(sender)||recipients.isEmpty()||recipients.size()>3||key.isBlank()||key.length()>500||key.chars().anyMatch(c->c<33||c>126))throw invalid();
        validateDatabase(env);
        return new MailValidationPolicy(true,recipients);
    }
    static boolean actualEmail(String address){
        if(!address.matches("^[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,63}$")||address.length()>254)return false;
        String domain=address.substring(address.lastIndexOf('@')+1);
        return !Set.of("example.com","example.net","example.org").contains(domain)
                &&!domain.matches(".*\\.(example\\.(com|net|org)|test|invalid|localhost|example|local)$");
    }
    private static IllegalStateException invalid(){return new IllegalStateException("Closed mail validation prerequisites missing or invalid");}
    private static void validateDatabase(Environment env){
        String legacy=env.getProperty("spring.data.mongodb.uri"),current=env.getProperty("spring.mongodb.uri");
        if(legacy!=null&&current!=null&&!legacy.equals(current))throw invalid();
        for(String prefix:List.of("spring.mongodb.","spring.data.mongodb.")){
            for(String suffix:List.of("database","host","port","username","password","authentication-database"))
                if(env.getProperty(prefix+suffix)!=null)throw invalid();
        }
        try{
            URI db=URI.create(current!=null?current:legacy!=null?legacy:"");
            String user=db.getRawUserInfo(),host=db.getHost(),path=db.getRawPath();
            if(!"mongodb+srv".equals(db.getScheme())||host==null||!host.matches("[a-z0-9][a-z0-9.-]*\\.mongodb\\.net")||
                    user==null||user.indexOf(':')<=0||user.endsWith(":")||db.getPort()!=-1||db.getRawFragment()!=null||
                    path==null||!path.matches(HostedValidationPolicy.profile(env,"hosted-mail-validation")?"/careeros_mail_validation_hosted_[a-z0-9_]{3,25}":"/careeros_mail_validation_[a-z0-9_]{3,35}"))throw invalid();
            Set<String> permissible=Set.of("retrywrites","w","authsource","appname","maxpoolsize","minpoolsize","serverselectiontimeoutms","connecttimeoutms","sockettimeoutms","timeoutms","tls","ssl");
            Set<String> seen=new HashSet<>();
            if(db.getRawQuery()!=null)for(String item:db.getRawQuery().split("&",-1)){
                int split=item.indexOf('=');if(split<1)throw invalid();
                String name=URLDecoder.decode(item.substring(0,split),StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
                String value=URLDecoder.decode(item.substring(split+1),StandardCharsets.UTF_8);
                if(!permissible.contains(name)||("timeoutms".equals(name)&&!HostedValidationPolicy.profile(env,"hosted-mail-validation"))||!seen.add(name)||value.isBlank()||
                        ("timeoutms".equals(name)&&(Integer.parseInt(value)<1000||Integer.parseInt(value)>10000))||
                        (Set.of("ssl","tls").contains(name)&&!"true".equalsIgnoreCase(value)))throw invalid();
            }
            if(HostedValidationPolicy.profile(env,"hosted-mail-validation")&&!seen.contains("timeoutms"))throw invalid();
        }catch(RuntimeException ignored){throw new IllegalStateException("Mail validation requires a dedicated authenticated TLS Atlas database");}
    }
}

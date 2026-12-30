package com.careeros.careeros_backend.security;
import com.careeros.careeros_backend.model.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import com.careeros.careeros_backend.config.MailValidationPolicy;
import com.careeros.careeros_backend.config.SessionValidationPolicy;
import com.careeros.careeros_backend.config.SyntheticErasurePolicy;
import org.springframework.stereotype.Component;
import java.util.*;
@Component
public class LocalAccountPolicy {
    private final boolean localBypass;
    private final Set<String> allowed;
    private final boolean loopback;
    private MailValidationPolicy mailValidation=new MailValidationPolicy(false,Set.of());
    private SyntheticErasurePolicy privacyValidation=new SyntheticErasurePolicy(false);
    private SessionValidationPolicy sessionValidation=new SessionValidationPolicy(false,Set.of(),1200,false);
    @Value("${careeros.hosted-pilot.enabled:false}") private boolean hostedPilot;
    @Value("${careeros.hosted-pilot.emails:}") private String hostedEmails = "";
    public LocalAccountPolicy(@Value("${server.address:127.0.0.1}") String bind,
                              @Value("${careeros.auth.allow-unverified-local:false}") boolean bypass,
                              @Value("${careeros.auth.local-test-emails:}") String localEmails){
        loopback=Set.of("127.0.0.1","localhost","::1").contains(bind);
        if(bypass&&!loopback)throw new IllegalStateException("Local test-account bypass requires loopback");
        localBypass=bypass&&loopback;
        allowed=new HashSet<>();Arrays.stream(localEmails.split(",")).map(AccountAccess::normalize).filter(s->!s.isBlank()).forEach(allowed::add);
    }
    @Autowired public void configureMailValidation(Environment env){mailValidation=MailValidationPolicy.from(env);sessionValidation=SessionValidationPolicy.from(env);privacyValidation=SyntheticErasurePolicy.from(env); }
    public boolean mailValidationEnabled(){return mailValidation.enabled();}
    public Set<String> mailValidationRecipients(){return mailValidation.recipients();}
    public boolean permitsMailValidationAddress(String email){return mailValidation.permitsAddress(email)&&sessionValidation.permitsAddress(email)&&(!privacyValidation.enabled()||SyntheticErasurePolicy.fixtureEmail(email));}
    public boolean permits(User user){
        if(!permitsMailValidationAddress(user.getEmail()))return false;
        if(sessionValidation.enabled())return Boolean.TRUE.equals(user.getIsEmailVerified())&&sessionValidation.permitsAddress(user.getEmail());
        if(hostedPilot&&mailValidation.enabled())return Boolean.TRUE.equals(user.getIsEmailVerified())&&mailValidation.permitsAddress(user.getEmail());
        if(hostedPilot) {
            String email=AccountAccess.normalize(user.getEmail());
            return Boolean.TRUE.equals(user.getIsEmailVerified())&&isReserved(email)&&Arrays.stream(hostedEmails.split(",")).map(AccountAccess::normalize).anyMatch(email::equals);
        }
        return Boolean.TRUE.equals(user.getIsEmailVerified())||isLocalTestAccount(user.getEmail());
    }
    public boolean isLocalTestAccount(String email){return localBypass&&(isReserved(email)||allowed.contains(AccountAccess.normalize(email)));}
    public boolean isLoopback(){return loopback;}
    public static boolean isReserved(String email){
        String e=AccountAccess.normalize(email);int at=e.lastIndexOf('@');if(at<=0)return false;
        String domain=e.substring(at+1);return Set.of("example.com","example.org","example.net").contains(domain)||domain.endsWith(".test");
    }
}

package com.careeros.careeros_backend.security;
import com.careeros.careeros_backend.model.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import com.careeros.careeros_backend.config.MailValidationPolicy;
import com.careeros.careeros_backend.config.HostedBetaPolicy;
import com.careeros.careeros_backend.config.SessionValidationPolicy;
import com.careeros.careeros_backend.config.SyntheticErasurePolicy;
import org.springframework.stereotype.Component;
import java.util.*;
@Component
public class LocalAccountPolicy {
    private final boolean localBypass;
    private final Set<String> allowed;
    private final boolean loopback;
    private HostedBetaPolicy beta;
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
    @Autowired public void configureMailValidation(Environment env){mailValidation=MailValidationPolicy.from(env);sessionValidation=SessionValidationPolicy.from(env);privacyValidation=SyntheticErasurePolicy.from(env);beta=HostedBetaPolicy.from(env); }
    public boolean mailValidationEnabled(){return mailValidation.enabled();}
    public Set<String> mailValidationRecipients(){return betaEnabled()?beta.recipients():mailValidation.recipients();}
    public boolean betaEnabled(){return beta!=null&&beta.enabled();}
    public boolean emailAllowlistedSignup(){return betaEnabled()&&beta.emailAllowlistedSignup();}
    public String emailSignupPrivacyVersion(){return emailAllowlistedSignup()?beta.privacyVersion():null;}
    public boolean permitsPending(User user){
        if(user==null||!permitsMailValidationAddress(user.getEmail()))return false;
        if(!betaEnabled())return true;
        if(emailAllowlistedSignup()){
            if(!beta.active()||!Objects.equals(beta.privacyVersion(),user.getBetaPrivacyVersion())||!beta.withinCohort(user.getBetaSignupAttestedAt()))return false;
            if(Boolean.FALSE.equals(user.getIsEmailVerified()))return user.getBetaAdultAcceptedAt()==null&&user.getBetaConsentAt()==null&&!Boolean.TRUE.equals(user.getDeletionPending());
            if(!Boolean.TRUE.equals(user.getIsEmailVerified())||!beta.withinCohort(user.getBetaConsentAt())||!Objects.equals(user.getBetaAdultAcceptedAt(),user.getBetaConsentAt())||user.getBetaConsentAt().isBefore(user.getBetaSignupAttestedAt()))return false;
        }
        return beta.active()&&Objects.equals(beta.privacyVersion(),user.getBetaPrivacyVersion())&&user.getBetaAdultAcceptedAt()!=null&&user.getBetaConsentAt()!=null&&user.getBetaAdultAcceptedAt().equals(user.getBetaConsentAt())&&!user.getBetaConsentAt().isBefore(beta.startsAt())&&user.getBetaConsentAt().isBefore(beta.expiresAt())&&!user.getBetaConsentAt().isAfter(java.time.Instant.now());
    }
    public boolean permitsMailValidationAddress(String email){if(betaEnabled())return beta.active()&&beta.permitsAddress(email);return mailValidation.permitsAddress(email)&&sessionValidation.permitsAddress(email)&&(!privacyValidation.enabled()||SyntheticErasurePolicy.fixtureEmail(email));}
    public boolean permits(User user){
        if(!permitsPending(user))return false;
        if(betaEnabled())return Boolean.TRUE.equals(user.getIsEmailVerified())&&!Boolean.TRUE.equals(user.getDeletionPending());
        if(sessionValidation.enabled())return Boolean.TRUE.equals(user.getIsEmailVerified())&&sessionValidation.permitsAddress(user.getEmail());
        if(hostedPilot&&mailValidation.enabled())return Boolean.TRUE.equals(user.getIsEmailVerified())&&mailValidation.permitsAddress(user.getEmail());
        if(hostedPilot) {
            String email=AccountAccess.normalize(user.getEmail());
            return Boolean.TRUE.equals(user.getIsEmailVerified())&&isReserved(email)&&Arrays.stream(hostedEmails.split(",")).map(AccountAccess::normalize).anyMatch(email::equals);
        }
        return Boolean.TRUE.equals(user.getIsEmailVerified())||isLocalTestAccount(user.getEmail());
    }
    public boolean isLocalTestAccount(String email){return !betaEnabled()&&localBypass&&(isReserved(email)||allowed.contains(AccountAccess.normalize(email)));}
    public boolean isLoopback(){return loopback;}
    public static boolean isReserved(String email){
        String e=AccountAccess.normalize(email);int at=e.lastIndexOf('@');if(at<=0)return false;
        String domain=e.substring(at+1);return Set.of("example.com","example.org","example.net").contains(domain)||domain.endsWith(".test");
    }
}

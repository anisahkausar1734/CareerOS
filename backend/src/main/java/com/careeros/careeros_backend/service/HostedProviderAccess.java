package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.config.HostedBetaPolicy;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.security.OwnerScope;
import org.springframework.stereotype.Component;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

/** Service-level defence for hosted invite provider operations. The explicit
 * header is a deliberate action/processing acknowledgement, not a credential.
 * Existing authenticated immutable owner, CSRF and route guards remain required. */
@Component
public class HostedProviderAccess {
    public static final String CONSENT="X-CareerOS-Provider-Consent";
    private final HostedBetaPolicy beta;
    private final UserRepository users;
    @org.springframework.beans.factory.annotation.Autowired
    public HostedProviderAccess(Environment env,UserRepository users){this(HostedBetaPolicy.from(env),users);}
    HostedProviderAccess(HostedBetaPolicy beta,UserRepository users){this.beta=beta;this.users=users;}
    boolean invite(){return beta.enabled();}
    boolean available(String provider){return !invite()||beta.full()&&beta.providerActive(provider);}
    void require(String provider){
        if(!invite())return;
        if(!available(provider))throw denied();
        String email=AccountAccess.currentEmail();
        var owner=OwnerScope.require(email);
        if(owner.legacyUnboundAllowed()||!beta.permitsAddress(email)||!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs))
            throw denied();
        var values=attrs.getRequest().getHeaders(CONSENT);
        if(values==null||!values.hasMoreElements()||!provider.equals(values.nextElement())||values.hasMoreElements())throw denied();
        if(users.findById(owner.accountId()).filter(owner::matches).filter(beta::permitsFullAccount).isEmpty())
            throw denied();
        if(!beta.providerActive(provider))throw denied();
    }
    static ResponseStatusException denied(){return new ResponseStatusException(HttpStatus.FORBIDDEN,"This provider needs current authorization and an explicitly confirmed own account action.");}
}

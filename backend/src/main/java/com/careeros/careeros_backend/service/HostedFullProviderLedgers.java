package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.config.HostedBetaPolicy;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** Separate fixed handover for each explicitly configured full invite
 * provider. An absent or expired capability must never fall back to the
 * local initializer, even if the other providers remain enabled. */
@Component
public class HostedFullProviderLedgers {
    private final boolean fullConfigured;
    private final Map<String,HostedValidationLedger> ledgers;
    @Autowired
    public HostedFullProviderLedgers(Environment env){
        this(env,HostedBetaPolicy.from(env),Instant.now());
    }
    HostedFullProviderLedgers(Environment env,HostedBetaPolicy policy,Instant now){
        fullConfigured=policy.full();
        Map<String,HostedValidationLedger> configured=new LinkedHashMap<>();
        if(fullConfigured)for(String provider:List.of("jsearch","groq","github")){
            if(policy.providerConfigured(provider)&&policy.providerActive(provider)){
                configured.put(provider,new HostedValidationLedger(env,true,provider,policy.providerExpiresAt(provider),
                    ()->policy.providerActive(provider),now,"careeros.full-provider."+provider+".ledger.",true));
            }
        }
        ledgers=Map.copyOf(configured);
    }
    HostedFullProviderLedgers(boolean fullConfigured,Map<String,HostedValidationLedger> ledgers){
        this.fullConfigured=fullConfigured;this.ledgers=Map.copyOf(ledgers);
    }
    public boolean fullConfigured(){return fullConfigured;}
    HostedValidationLedger select(String provider,HostedValidationLedger synthetic){
        if(!fullConfigured)return synthetic;
        var ledger=ledgers.get(provider);
        if(ledger==null)throw HostedValidationLedger.unavailable();
        return ledger;
    }
}

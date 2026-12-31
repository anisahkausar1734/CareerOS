package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.config.MailValidationPolicy;
import com.careeros.careeros_backend.config.HostedBetaPolicy;
import com.careeros.careeros_backend.security.AuthRateStore;
import com.careeros.careeros_backend.security.LocalAccountPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration
public class AccountMailConfiguration {
    @Bean public AccountMailDelivery accountMailDelivery(Environment env,LocalAccountPolicy accounts,AuthRateStore rate){
        HostedBetaPolicy beta=HostedBetaPolicy.from(env);
        if(beta.enabled())return new BrevoMailTransport(beta.sender(),beta.apiKey(),beta.recipients(),rate,5);
        MailValidationPolicy policy=MailValidationPolicy.from(env);
        if(policy.enabled())return new BrevoMailTransport(env.getProperty("careeros.mail-validation.sender"),
                env.getProperty("careeros.mail-validation.api-key"),policy.recipients(),rate);
        return new LoopbackMailpitDelivery(accounts,env.getProperty("careeros.auth.mailpit-enabled",Boolean.class,false));
    }
}

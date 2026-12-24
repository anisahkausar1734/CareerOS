package com.careeros.careeros_backend.sessionvalidation;

import com.careeros.careeros_backend.config.SessionValidationPolicy;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/** The experimental artifact must never accidentally run the normal or hosted application. */
@Configuration(proxyBeanMethods=false)
public class SessionValidationBuildGuard {
    @Bean static BeanFactoryPostProcessor sessionValidationArtifactGuard(Environment env){
        return factory->{
            if(!SessionValidationPolicy.from(env).enabled())
                throw new IllegalStateException("The session-validation artifact is restricted to the dedicated synthetic loopback profile");
        };
    }
}

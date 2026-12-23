package com.careeros.careeros_backend.config;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
@Configuration
@ConditionalOnProperty(name="careeros.privacy.single-instance-erase",havingValue="true")
@EnableScheduling
public class LocalPrivacyRetryConfig {}

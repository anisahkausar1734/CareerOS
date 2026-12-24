package com.careeros.careeros_backend.sessionvalidation;

import com.careeros.careeros_backend.config.SessionValidationPolicy;
import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import com.careeros.careeros_backend.repository.UserRepository;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.session.config.annotation.web.http.EnableSpringHttpSession;
import org.springframework.session.web.http.CookieHttpSessionIdResolver;
import org.springframework.session.web.http.DefaultCookieSerializer;
import org.springframework.session.web.http.HttpSessionIdResolver;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/** Included only in the validation Maven profile; not part of the normal or hosted build. */
@Configuration(proxyBeanMethods=false)
@Profile("session-validation")
@ConditionalOnProperty(name="careeros.session-validation.enabled",havingValue="true")
@EnableSpringHttpSession
public class SessionValidationConfiguration {
    @Bean StrictMongoSessionRepository sessionRepository(MongoTemplate mongo,Environment env){
        SessionValidationPolicy policy=SessionValidationPolicy.from(env);
        if(!policy.enabled())throw new IllegalStateException("Session validation unavailable");
        StrictMongoSessionRepository repository=new StrictMongoSessionRepository(mongo,Duration.ofSeconds(policy.idleSeconds()));
        repository.ensureIndexes();
        return repository;
    }

    @Bean HttpSessionIdResolver httpSessionIdResolver(){
        // Only loopback HTTP is released for this experiment. This cookie configuration
        // must NOT be reused for public HTTPS; the release guard forbids non-loopback.
        var serializer=new DefaultCookieSerializer();
        serializer.setCookieName("JSESSIONID");serializer.setCookiePath("/");
        serializer.setUseHttpOnlyCookie(true);serializer.setUseSecureCookie(false);
        serializer.setSameSite("Lax");serializer.setCookieMaxAge(-1);
        serializer.setUseBase64Encoding(false);
        var resolver=new CookieHttpSessionIdResolver();resolver.setCookieSerializer(serializer);return resolver;
    }

    @Bean @ConditionalOnProperty(name="careeros.session-validation.seed",havingValue="true")
    ApplicationRunner seedSyntheticFixtures(Environment env,UserRepository users,StudentProfileRepository profiles,PasswordEncoder encoder){
        return args->{
            var policy=SessionValidationPolicy.from(env);
            if(!policy.enabled()||!policy.seed()||users.count()!=0||profiles.count()!=0)
                throw new IllegalStateException("Session validation requires a new empty fixture database; no overwrite");
            String a=env.getProperty("careeros.session-validation.password-a"),b=env.getProperty("careeros.session-validation.password-b");
            if(!validPassword(a)||!validPassword(b)||a.equals(b))
                throw new IllegalStateException("Two different ephemeral fixture passwords are required");
            fixture(users,profiles,encoder,SessionValidationPolicy.ACCOUNT_A,a,"Synthetic A");
            fixture(users,profiles,encoder,SessionValidationPolicy.ACCOUNT_B,b,"Synthetic B");
            java.util.logging.Logger.getLogger(SessionValidationConfiguration.class.getName()).info("CAREEROS_SESSION_FIXTURE_READY");
        };
    }
    private static boolean validPassword(String password){return password!=null&&password.length()>=12&&password.getBytes(StandardCharsets.UTF_8).length<=72;}
    private static void fixture(UserRepository users,StudentProfileRepository profiles,PasswordEncoder encoder,String email,String password,String name){
        users.insert(User.builder().email(email).fullName(name).password(encoder.encode(password)).role("STUDENT")
            .isActive(true).isEmailVerified(true).authVersion(0L).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build());
        profiles.insert(StudentProfile.builder().email(email).fullName(name).currentYear("1st Year").exploring(true)
            .skills(List.of("Java")).interests(List.of()).hasResume(false).build());
    }
}

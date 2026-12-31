package com.careeros.careeros_backend.config;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Set;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.core.env.Environment;

/** Only local development and the closed synthetic pilot are released. */
final class ReleaseModePolicy {
    private static final Set<String> BLOCKED_PROFILES=Set.of("prod","production","public","real","real-student","real-students");
    private ReleaseModePolicy(){}

    static void validate(Environment env,boolean hosted){
        for(String profile:env.getActiveProfiles())rejectUnreleasedProfile(profile);
        for(String profile:env.getDefaultProfiles())rejectUnreleasedProfile(profile);
        if(!"none".equalsIgnoreCase(env.getProperty("server.forward-headers-strategy","none"))||
            env.getProperty("server.tomcat.remoteip.remote-ip-header")!=null||
            env.getProperty("server.tomcat.remoteip.protocol-header")!=null)
            throw new IllegalStateException("Forwarded header attribution is not released");
        if(env.getProperty("spring.mvc.log-request-details",Boolean.class,false)||env.getProperty("server.tomcat.accesslog.enabled",Boolean.class,false)||
            env.getProperty("server.error.include-exception",Boolean.class,false)||
            java.util.List.of("message","stacktrace","binding-errors").stream().anyMatch(key->!"never".equalsIgnoreCase(env.getProperty("server.error.include-"+key,"never"))))
            throw new IllegalStateException("Request payload/error logging is not released");
        HostedValidationPolicy validation=HostedValidationPolicy.from(env);
        HostedBetaPolicy beta=HostedBetaPolicy.from(env);
        boolean mailProfile=java.util.Arrays.asList(env.getActiveProfiles()).contains("mail-validation")||validation.mail();
        boolean mailValidation=env.getProperty("careeros.mail-validation.enabled",Boolean.class,false);
        if(env.getProperty("careeros.auth.mail-validation.enabled",Boolean.class,false))throw new IllegalStateException("Use the dedicated mail-validation release configuration");
        String bind=env.getProperty("server.address","127.0.0.1").toLowerCase(Locale.ROOT);
        if(mailProfile!=mailValidation||(mailValidation&&hosted&&!validation.mail()))
            throw new IllegalStateException("Mail validation requires its dedicated local-only profile and explicit opt-in");
        if(!hosted&&!Set.of("127.0.0.1","localhost","::1","[::1]").contains(bind))
            throw new IllegalStateException("Non-hosted release modes must bind to loopback");
        if(env.getProperty("careeros.production.enabled",Boolean.class,false))throw new IllegalStateException("Real-student production is not released");
        SessionValidationPolicy sessionValidation=SessionValidationPolicy.from(env);
        if(sessionValidation.enabled()){
            if(hosted||mailValidation)throw new IllegalStateException("Session validation must remain isolated");
            SessionValidationPolicy.requireValidationBuild();
        }
        SyntheticErasurePolicy privacyValidation=SyntheticErasurePolicy.from(env);
        String expected=beta.enabled()?(beta.full()?"hosted-invite-full":"hosted-invite-beta"):validation.integration()?"hosted-integration-validation":validation.mail()?"hosted-mail-validation":hosted?"hosted-synthetic":mailValidation?"mail-validation":sessionValidation.enabled()?"session-validation":privacyValidation.enabled()?"privacy-validation":"local";
        String requested=env.getProperty("careeros.release.mode",expected).strip().toLowerCase(Locale.ROOT);
        if(!expected.equals(requested))throw new IllegalStateException("CareerOS supports only local, isolated validation, or closed hosted-synthetic release modes");
        if(!hosted&&java.util.Arrays.asList(env.getActiveProfiles()).contains("hosted-pilot"))
            throw new IllegalStateException("Hosted pilot profile must enforce its closed-pilot policy");
        // Match the explicitly configured defaults. No URL rewriting, broader domain,
        // persistent tracking cookie or insecure override can silently change the session boundary.
        if(env.getProperty("server.servlet.session.persistent",Boolean.class,false)||
            !"JSESSIONID".equals(env.getProperty("server.servlet.session.cookie.name","JSESSIONID"))||
            !env.getProperty("server.servlet.session.cookie.http-only",Boolean.class,true)||
            !"lax".equalsIgnoreCase(env.getProperty("server.servlet.session.cookie.same-site","lax"))||
            !"/".equals(env.getProperty("server.servlet.session.cookie.path","/"))||
            !env.getProperty("server.servlet.session.cookie.domain","").isBlank()||
            !Set.of("","/").contains(env.getProperty("server.servlet.context-path","")))
            throw new IllegalStateException("Cookie security configuration is unsupported");
        String tracking=env.getProperty("server.servlet.session.tracking-modes","cookie");
        String indexedMode=env.getProperty("server.servlet.session.tracking-modes[0]");
        if(!"cookie".equalsIgnoreCase(tracking.strip())||
            (indexedMode!=null&&!"cookie".equalsIgnoreCase(indexedMode.strip()))||
            env.containsProperty("server.servlet.session.tracking-modes[1]"))
            throw new IllegalStateException("Only cookie-based session tracking is released");
        Duration idle=parseDuration(env.getProperty("server.servlet.session.timeout","30m"));
        if(idle.isZero()||idle.isNegative()||idle.compareTo(Duration.ofMinutes(30))>0)
            throw new IllegalStateException("Session idle timeout must be positive and no greater than 30 minutes");
        Duration cookieAge=parseDuration(env.getProperty("server.servlet.session.cookie.max-age","-1s"));
        if(cookieAge.compareTo(Duration.ofSeconds(-1))!=0)
            throw new IllegalStateException("Persistent session cookies are not released");
        if(hosted&&!env.getProperty("server.servlet.session.cookie.secure",Boolean.class,false))
            throw new IllegalStateException("Hosted session cookies must be secure");
    }

    private static void rejectUnreleasedProfile(String profile){
        String name=profile.strip().toLowerCase(Locale.ROOT).replace('_','-');
        if(BLOCKED_PROFILES.contains(name)||BLOCKED_PROFILES.stream().anyMatch(prefix->name.startsWith(prefix+"-")))
            throw new IllegalStateException("Real-student/public production profiles are not released");
    }

    private static Duration parseDuration(String value){
        try{return DurationStyle.detectAndParse(value,ChronoUnit.SECONDS);}
        catch(RuntimeException ignored){throw new IllegalStateException("Invalid session duration configuration");}
    }
}

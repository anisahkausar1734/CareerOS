package com.careeros.careeros_backend.config;

import com.careeros.careeros_backend.security.LocalAccountPolicy;
import org.springframework.core.env.Environment;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Closed synthetic pilot, not production; all settings must opt in explicitly. */
public record HostedPilotPolicy(boolean enabled, String origin, String host, HostedValidationPolicy validation, HostedBetaPolicy beta) {
    public HostedPilotPolicy(boolean enabled,String origin,String host){this(enabled,origin,host,HostedValidationPolicy.disabled(),HostedBetaPolicy.disabled());}
    public HostedPilotPolicy(boolean enabled,String origin,String host,HostedValidationPolicy validation){this(enabled,origin,host,validation,HostedBetaPolicy.disabled());}
    public static HostedPilotPolicy from(Environment env) {
        boolean enabled=env.getProperty("careeros.hosted-pilot.enabled",Boolean.class,false);
        HostedValidationPolicy validation=HostedValidationPolicy.from(env);
        HostedBetaPolicy beta=HostedBetaPolicy.from(env);
        ReleaseModePolicy.validate(env,enabled);
        if (!enabled) return new HostedPilotPolicy(false,"","");
        if (!Arrays.asList(env.getActiveProfiles()).contains("hosted-pilot") ||
            (!beta.enabled()&&!validation.mail()&&!env.getProperty("careeros.hosted-pilot.synthetic-ack",Boolean.class,false)) ||
            !"0.0.0.0".equals(env.getProperty("server.address")) ||
            !env.getProperty("server.servlet.session.cookie.secure",Boolean.class,false) ||
            !env.getProperty("server.servlet.session.cookie.http-only",Boolean.class,false) ||
            !"lax".equalsIgnoreCase(env.getProperty("server.servlet.session.cookie.same-site","")) ||
            env.getProperty("careeros.privacy.single-instance-erase",Boolean.class,false) ||
            env.getProperty("careeros.auth.allow-unverified-local",Boolean.class,false) ||
            env.getProperty("careeros.auth.mailpit-enabled",Boolean.class,false) ||
            !"none".equalsIgnoreCase(env.getProperty("server.forward-headers-strategy","")) ||
            !"none".equalsIgnoreCase(env.getProperty("server.request.header.forwarded.strategy","none")))
            throw new IllegalStateException("Hosted synthetic pilot prerequisites missing");
        String origin=env.getProperty("careeros.hosted-pilot.origin","");
        URI uri;
        try { uri=URI.create(origin); } catch (IllegalArgumentException ignored) { throw new IllegalStateException("Hosted pilot origin must be exact HTTPS Render URL"); }
        String host=uri.getHost();
        if (host==null||!"https".equals(uri.getScheme())||!host.matches("[a-z0-9][a-z0-9-]*\\.onrender\\.com")||
            !origin.equals("https://"+host)||!origin.equals(env.getProperty("RENDER_EXTERNAL_URL","")))
            throw new IllegalStateException("Hosted pilot origin must match Render's exact HTTPS URL");
        if(validation.mail()){MailValidationPolicy.from(env);return new HostedPilotPolicy(true,origin,host,validation);}
        Set<String> emails=Arrays.stream(env.getProperty("careeros.hosted-pilot.emails","").split(",")).map(s->s.trim().toLowerCase(Locale.ROOT)).filter(s->!s.isEmpty()).collect(Collectors.toSet());
        if(!beta.enabled()&&(emails.isEmpty()||emails.size()>10||emails.stream().anyMatch(e->e.length()>254||!e.matches("^[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,63}$")||!LocalAccountPolicy.isReserved(e))))
            throw new IllegalStateException("Hosted pilot requires 1–10 reserved fictional allowlisted accounts");
        // Parse the config only: no DNS or remote connection in this gate or its tests.
        // The Mongo driver independently validates and establishes TLS at runtime.
        // Never print the URI or parser exception (credentials may be present).
        // Prevent a separately configured database/credentials from changing the validated synthetic target.
        for(String prefix:java.util.List.of("spring.mongodb.","spring.data.mongodb."))
            for(String option:java.util.List.of("database","host","port","username","password","authentication-database"))
                if(env.getProperty(prefix+option)!=null)throw new IllegalStateException("Hosted pilot requires only the dedicated TLS Mongo URI; separate database overrides are not released");
        String legacyMongo=env.getProperty("spring.data.mongodb.uri");
        String currentMongo=env.getProperty("spring.mongodb.uri");
        if(legacyMongo!=null&&currentMongo!=null&&!legacyMongo.equals(currentMongo))throw new IllegalStateException("Conflicting hosted pilot database settings");
        String mongo=currentMongo!=null?currentMongo:legacyMongo!=null?legacyMongo:"";
        try {
            URI db=URI.create(mongo);
            String dbHost=db.getHost(), userInfo=db.getRawUserInfo(), path=db.getRawPath();
            if(!"mongodb+srv".equals(db.getScheme())||dbHost==null||!dbHost.matches("[a-z0-9][a-z0-9.-]*\\.mongodb\\.net")||
                userInfo==null||userInfo.indexOf(':')<=0||userInfo.endsWith(":")||db.getPort()!=-1||db.getRawFragment()!=null||
                path==null||!path.matches(beta.enabled()?HostedBetaPolicy.DATABASE_PATTERN:validation.integration()?"/careeros_hosted_synthetic_v_[a-z0-9_]{3,10}":"/careeros_hosted_synthetic_[a-z0-9_]{3,40}"))throw new IllegalArgumentException();
            String query=db.getRawQuery();
            Set<String> allowedOptions=Set.of("retrywrites","w","authsource","appname","maxpoolsize","minpoolsize","serverselectiontimeoutms","connecttimeoutms","sockettimeoutms","timeoutms","tls","ssl");
            Set<String> seen=new HashSet<>();
            if(query!=null) for(String item:query.split("&",-1)){
                int split=item.indexOf('=');
                if(split<1)throw new IllegalArgumentException();
                String option=URLDecoder.decode(item.substring(0,split),StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
                String value=URLDecoder.decode(item.substring(split+1),StandardCharsets.UTF_8);
                if(!allowedOptions.contains(option)||!seen.add(option)||value.isBlank()||
                    ("timeoutms".equals(option)&&(Integer.parseInt(value)<1000||Integer.parseInt(value)>10000))||
                    (("tls".equals(option)||"ssl".equals(option))&&!"true".equalsIgnoreCase(value))||
                    (beta.enabled()&&"w".equals(option)&&!"majority".equals(value)))throw new IllegalArgumentException();
            }
            if(beta.enabled()&&!seen.containsAll(Set.of("tls","w","timeoutms","serverselectiontimeoutms","connecttimeoutms","sockettimeoutms")))throw new IllegalArgumentException();
            if(env.getProperty("careeros.ops.admission-enabled",Boolean.class,false)&&!seen.contains("timeoutms"))
                throw new IllegalArgumentException();
        } catch (RuntimeException ignored) { throw new IllegalStateException("Hosted pilot requires a dedicated authenticated TLS Atlas synthetic database"); }
        return new HostedPilotPolicy(true,origin,host,validation,beta);
    }
}

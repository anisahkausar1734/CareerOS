package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.config.HostedBetaPolicy;
import com.careeros.careeros_backend.config.HostedValidationPolicy;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.net.URI;
import java.time.*;
import java.util.Set;

/** Runtime secret, never persisted or forwarded. PAT scope is an operator
 * attestation, not a capability inferred from its opaque token string. */
final class GitHubPublicReadCredential {
    private static final String PREFIX="careeros.github.public-auth.";
    private final String token;
    private final Instant expires;
    private final Clock clock;
    private GitHubPublicReadCredential(String token,Instant expires,Clock clock){this.token=token;this.expires=expires;this.clock=clock;}
    static GitHubPublicReadCredential disabled(){return new GitHubPublicReadCredential("",Instant.EPOCH,Clock.systemUTC());}
    static GitHubPublicReadCredential from(Environment env){
        if(!env.getProperty(PREFIX+"enabled",Boolean.class,false)){if(!env.getProperty(PREFIX+"token","").isBlank())throw invalid();return disabled();}
        return from(env,HostedBetaPolicy.from(env),HostedValidationPolicy.from(env),Clock.systemUTC());
    }
    static GitHubPublicReadCredential from(Environment env,HostedBetaPolicy beta,HostedValidationPolicy validation,Clock clock){
        boolean enabled=env.getProperty(PREFIX+"enabled",Boolean.class,false);
        String value=env.getProperty(PREFIX+"token","");
        if(!enabled){if(!value.isBlank())throw invalid();return disabled();}
        boolean full=beta.full()&&beta.providerConfigured("github");
        boolean fixture=validation.integration()&&"github".equals(validation.provider());
        if(full==fixture)throw invalid();
        for(String flag:Set.of("public-only-ack","operator-ack","free-plan-ack","credential-expiry-ack"))
            if(!"true".equals(env.getProperty(PREFIX+flag)))throw invalid();
        // Syntax rejects classic PATs and controls. Cannot prove scopes/permissions.
        if(!value.matches("github_pat_[A-Za-z0-9_]{30,250}"))throw invalid();
        Instant expiry;
        try{expiry=Instant.parse(env.getProperty(PREFIX+"expires-at",""));}catch(RuntimeException e){throw invalid();}
        Instant scopeEnd=full?beta.providerExpiresAt("github"):validation.expiresAt();
        // An already expired lease never re-enables on restart, but does not
        // prevent the deterministic full workspace starting after expiry.
        if(expiry.isAfter(scopeEnd)||expiry.isAfter(clock.instant().plus(Duration.ofHours(1)))||fixture&&!expiry.isAfter(clock.instant()))throw invalid();
        return new GitHubPublicReadCredential(value,expiry,clock);
    }
    static boolean apiEndpoint(URI uri){
        if(uri==null||!"https".equals(uri.getScheme())||!"api.github.com".equals(uri.getHost())||uri.getPort()!=-1||uri.getRawUserInfo()!=null||uri.getRawFragment()!=null)return false;
        String path=uri.getRawPath(),query=uri.getRawQuery();
        if(path==null||path.contains("..")||path.contains("//"))return false;
        String root="/repos/[a-z0-9][a-z0-9-]{0,38}/[a-z0-9_.-]{1,100}";
        if(path.matches(root))return query==null;
        if(path.matches(root+"/git/(commits|blobs)/[a-f0-9]{40}")||path.matches(root+"/zipball/[a-f0-9]{40}"))return query==null;
        if(path.matches(root+"/git/ref/heads/[A-Za-z0-9_.%/-]{1,600}"))return query==null;
        return path.matches(root+"/git/trees/[A-Za-z0-9_.%/-]{1,600}")&&"recursive=1".equals(query);
    }
    void authorize(URI uri,HttpHeaders headers){
        if(token.isEmpty())return;
        if(!apiEndpoint(uri)||!clock.instant().plusSeconds(15).isBefore(expires))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Public GitHub authentication scope is unavailable.");
        headers.setBearerAuth(token);
    }
    private static IllegalStateException invalid(){return new IllegalStateException("Hosted GitHub public-read credential prerequisites missing or invalid");}
    @Override public String toString(){return "GitHubPublicReadCredential[redacted]";}
}

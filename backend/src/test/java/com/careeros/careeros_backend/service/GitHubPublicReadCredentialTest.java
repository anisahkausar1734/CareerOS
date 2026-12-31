package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.config.*;
import java.time.*;
import java.net.URI;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.http.*;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class GitHubPublicReadCredentialTest {
    static final Instant NOW=HostedProviderAccessPolicyFixture.NOW;
    static final Clock CLOCK=Clock.fixed(NOW,ZoneOffset.UTC);
    static final String KEY="github_pat_"+"fixtureOnly".repeat(5), PREFIX="careeros.github.public-auth.";
    static final String ROOT="https://api.github.com/repos/fakeowner/fakerepo", META="{\"private\":false,\"visibility\":\"public\",\"full_name\":\"fakeowner/fakerepo\",\"default_branch\":\"main\"}";
    static MockEnvironment env(){
        var e=new MockEnvironment().withProperty(PREFIX+"enabled","true").withProperty(PREFIX+"token",KEY).withProperty(PREFIX+"expires-at",NOW.plusSeconds(120).toString());
        for(String flag:List.of("public-only-ack","operator-ack","free-plan-ack","credential-expiry-ack"))e.setProperty(PREFIX+flag,"true");
        return e;
    }
    static GitHubPublicReadCredential configured(MockEnvironment e){return GitHubPublicReadCredential.from(e,HostedProviderAccessPolicyFixture.enabled("github"),HostedValidationPolicy.from(new MockEnvironment()),CLOCK);}
    @Test void offRejectsUnexpectedTokenAndLocalOrOtherModes(){
        var local=new MockEnvironment();assertThrows(IllegalStateException.class,()->GitHubPublicReadCredential.from(local.withProperty(PREFIX+"token",KEY)));
        assertThrows(IllegalStateException.class,()->GitHubPublicReadCredential.from(env()));
        assertThrows(IllegalStateException.class,()->GitHubPublicReadCredential.from(env(),HostedProviderAccessPolicyFixture.enabled("jsearch"),HostedValidationPolicy.from(new MockEnvironment()),CLOCK));
        for(String flag:List.of("public-only-ack","operator-ack","free-plan-ack","credential-expiry-ack"))assertThrows(IllegalStateException.class,()->configured(env().withProperty(PREFIX+flag,"false")));
        assertThrows(IllegalStateException.class,()->configured(env().withProperty(PREFIX+"token","ghp_"+"x".repeat(60))));
        assertThrows(IllegalStateException.class,()->configured(env().withProperty(PREFIX+"expires-at",NOW.plusSeconds(301).toString())));
    }
    @Test void isolatedFixtureIsExplicitlySelectedAndOtherProviderRefuses(){
        var noBeta=HostedBetaPolicy.from(new MockEnvironment());
        var c=GitHubPublicReadCredential.from(env(),noBeta,HostedProviderAccessPolicyFixture.validation("github"),CLOCK);
        var h=new HttpHeaders();c.authorize(URI.create(ROOT),h);assertEquals("Bearer "+KEY,h.getFirst(HttpHeaders.AUTHORIZATION));
        assertThrows(IllegalStateException.class,()->GitHubPublicReadCredential.from(env(),noBeta,HostedProviderAccessPolicyFixture.validation("jsearch"),CLOCK));
        assertThrows(IllegalStateException.class,()->GitHubPublicReadCredential.from(env().withProperty(PREFIX+"expires-at",NOW.minusSeconds(1).toString()),noBeta,HostedProviderAccessPolicyFixture.validation("github"),CLOCK));
    }
    @Test void exactHostPathsAndExpiryNoFallback(){
        var c=configured(env());var h=new HttpHeaders();c.authorize(URI.create(ROOT),h);assertEquals("Bearer "+KEY,h.getFirst(HttpHeaders.AUTHORIZATION));
        assertFalse(c.toString().contains(KEY));
        for(String path:List.of("http://api.github.com/repos/fakeowner/fakerepo","https://api.github.com.evil.example/repos/fakeowner/fakerepo","https://api.github.com:443/repos/fakeowner/fakerepo","https://codeload.github.com/fakeowner/fakerepo/legacy.zip/"+"a".repeat(40),"https://api.github.com/user","https://api.github.com/repos/fakeowner/fakerepo?token=x",ROOT+"/git/trees/main?recursive=2",ROOT+"/issues",ROOT+"/git/blobs/../private")){
            var rejected=new HttpHeaders();assertThrows(ResponseStatusException.class,()->c.authorize(URI.create(path),rejected));assertNull(rejected.getFirst(HttpHeaders.AUTHORIZATION));
        }
        var expired=configured(env().withProperty(PREFIX+"expires-at",NOW.minusSeconds(1).toString()));
        assertEquals(503,assertThrows(ResponseStatusException.class,()->expired.authorize(URI.create(ROOT),new HttpHeaders())).getStatusCode().value());
    }
    @Test void authenticatedPinnedArchiveNeverForwardsBearerToCodeload() throws Exception {
        var mapper=new ObjectMapper();String commit="a".repeat(40),treeSha="b".repeat(40),path="src/main/java/A.java";
        byte[] code="class A { public int add(int x) { return x+1; } }".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String tree=mapper.writeValueAsString(Map.of("sha",treeSha,"truncated",false,"tree",List.of(Map.of("path",path,"type","blob","mode","100644","size",code.length,"sha",PublicRepositoryEvidenceService.gitBlobSha(code)))));
        byte[] zip=PublicArchiveInspectorTest.zip(Map.of("fakeowner-fakerepo-aaaaaaa/"+path,code));
        var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
        String download="https://codeload.github.com/fakeowner/fakerepo/legacy.zip/"+commit;
        server.expect(requestTo(ROOT)).andExpect(header(HttpHeaders.AUTHORIZATION,"Bearer "+KEY)).andRespond(withSuccess(META,MediaType.APPLICATION_JSON));
        server.expect(requestTo(ROOT+"/git/ref/heads/main")).andExpect(header(HttpHeaders.AUTHORIZATION,"Bearer "+KEY)).andRespond(withSuccess(mapper.writeValueAsString(Map.of("ref","refs/heads/main","object",Map.of("type","commit","sha",commit))),MediaType.APPLICATION_JSON));
        server.expect(requestTo(ROOT+"/git/commits/"+commit)).andExpect(header(HttpHeaders.AUTHORIZATION,"Bearer "+KEY)).andRespond(withSuccess(mapper.writeValueAsString(Map.of("sha",commit,"tree",Map.of("sha",treeSha))),MediaType.APPLICATION_JSON));
        server.expect(requestTo(ROOT+"/git/trees/"+treeSha+"?recursive=1")).andExpect(header(HttpHeaders.AUTHORIZATION,"Bearer "+KEY)).andRespond(withSuccess(tree,MediaType.APPLICATION_JSON));
        server.expect(requestTo(ROOT+"/zipball/"+commit)).andExpect(header(HttpHeaders.AUTHORIZATION,"Bearer "+KEY)).andRespond(withStatus(HttpStatus.FOUND).location(URI.create(download)));
        server.expect(requestTo(download)).andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION)).andRespond(withSuccess(zip,MediaType.APPLICATION_OCTET_STREAM));
        var svc=new PublicRepositoryEvidenceService(budget,mapper,builder.build());svc.configurePublicCredential(configured(env()));
        assertEquals("CHECKED_ARCHIVE",svc.analyze(new PublicRepositoryEvidenceService.Request("https://github.com/fakeowner/fakerepo",false,null,true,true)).sourceStatus());
        verify(budget,times(6)).reserve();server.verify();
    }
    @Test void privateMetadataAndRestrictedResponseStopWithoutFurtherRequest(){
        for(int status:List.of(200,401,403,429)){
            var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
            server.expect(requestTo(ROOT)).andExpect(header(HttpHeaders.AUTHORIZATION,"Bearer "+KEY)).andRespond(withStatus(HttpStatus.valueOf(status)).body(status==200?META.replace("\"private\":false","\"private\":true").replace("\"public\"","\"private\""):"untrusted body").contentType(MediaType.APPLICATION_JSON));
            var svc=new PublicRepositoryEvidenceService(budget,new ObjectMapper(),builder.build());svc.configurePublicCredential(configured(env()));
            var request=new PublicRepositoryEvidenceService.Request("https://github.com/fakeowner/fakerepo",false,null,true,true);
            assertEquals(status==200?404:status==401?503:429,assertThrows(ResponseStatusException.class,()->svc.analyze(request)).getStatusCode().value());
            if(status!=200)assertEquals(429,assertThrows(ResponseStatusException.class,()->svc.analyze(request)).getStatusCode().value());
            verify(budget,times(1)).reserve();server.verify();
        }
    }
    @Test void diagnosticWhitelistsBoundedNumbersAndDoesNotClaimSecondaryWithCertainty(){
        var h=new HttpHeaders();h.set("X-RateLimit-Remaining","0");h.set("X-RateLimit-Reset","1798682400");h.set("Retry-After","61");
        assertEquals("GitHub upstream failure: stage=API status=403 category=PRIMARY_LIMIT_REPORTED remaining=0 resetEpoch=1798682400 retrySeconds=61",GitHubUpstreamDiagnostic.message("API",403,h));
        h.set("X-RateLimit-Remaining",KEY);h.set("X-RateLimit-Reset","9999999999999");h.set("Retry-After","99999999");h.set("Authorization",KEY);
        String value=GitHubUpstreamDiagnostic.message(KEY,429,h);
        assertEquals("GitHub upstream failure: stage=OTHER status=429 category=RESTRICTED_OR_SECONDARY remaining=unknown resetEpoch=unknown retrySeconds=unknown",value);
        assertFalse(value.contains(KEY));
    }
}

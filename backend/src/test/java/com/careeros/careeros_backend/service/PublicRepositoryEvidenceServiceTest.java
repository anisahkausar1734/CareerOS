package com.careeros.careeros_backend.service;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.http.*;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class PublicRepositoryEvidenceServiceTest {
    private static final String META="{\"private\":false,\"visibility\":\"public\",\"full_name\":\"fakeowner/fakerepo\",\"default_branch\":\"main\",\"language\":\"Java\"}";
    private static final String TREE="{\"truncated\":false,\"tree\":[{\"path\":\"README.md\",\"type\":\"blob\",\"mode\":\"100644\"},{\"path\":\"pom.xml\",\"type\":\"blob\",\"mode\":\"100644\"},{\"path\":\"src/main/java/A.java\",\"type\":\"blob\",\"mode\":\"100644\"},{\"path\":\"src/test/java/ATest.java\",\"type\":\"blob\",\"mode\":\"100644\"},{\"path\":\"Dockerfile\",\"type\":\"blob\",\"mode\":\"120000\"}]}";
    private static final PublicRepositoryEvidenceService.Request REQUEST=new PublicRepositoryEvidenceService.Request("https://github.com/FakeOwner/FakeRepo.git",false);
    @Test void fixedEndpointsNoCredentialsAndCache(){
        var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo")).andExpect(headerDoesNotExist("Authorization")).andRespond(withSuccess(META,MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/trees/main?recursive=1")).andExpect(headerDoesNotExist("Authorization")).andRespond(withSuccess(TREE,MediaType.APPLICATION_JSON));
        var service=new PublicRepositoryEvidenceService(budget,new ObjectMapper(),builder.build());
        var report=service.analyze(REQUEST);assertEquals(4,report.observedSignals());assertEquals(57,report.evidenceCoverage());assertEquals(5,report.inspectedEntries());assertEquals("NOT_ASSESSED",report.assessments().get(7).status());
        assertEquals("NOT_FOUND",report.assessments().get(6).status());assertFalse(report.cacheHit());assertTrue(service.analyze(REQUEST).cacheHit());verify(budget,times(2)).reserve();server.verify();
    }
    @Test void invalidUrlsAndBudgetStopBeforeRequests(){
        var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();var service=new PublicRepositoryEvidenceService(budget,new ObjectMapper(),builder.build());
        for(String url:new String[]{"https://evil.test/a/b","https://github.com.evil.test/a/b","https://github.com/a/b/tree/main","https://github.com/a/..","https://github.com/a/b?token=test","https://github.com/a/%2e%2e","https://user@github.com/a/b","http://github.com/a/b"})
            assertEquals(400,assertThrows(ResponseStatusException.class,()->service.analyze(new PublicRepositoryEvidenceService.Request(url,false))).getStatusCode().value());
        verifyNoInteractions(budget);doThrow(new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS)).when(budget).reserve();
        assertEquals(429,assertThrows(ResponseStatusException.class,()->service.analyze(REQUEST)).getStatusCode().value());server.verify();
    }
    @Test void privateRepositoryNeverFetchesTree(){
        var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();var service=new PublicRepositoryEvidenceService(budget,new ObjectMapper(),builder.build());
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo")).andRespond(withSuccess(META.replace("\"private\":false","\"private\":true"),MediaType.APPLICATION_JSON));
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.analyze(REQUEST)).getStatusCode().value());server.verify();verify(budget,times(1)).reserve();
    }
    @Test void partialTreeDoesNotInferMissingOrScore() throws Exception {
        var r=PublicRepositoryEvidenceService.report(PublicRepositoryEvidenceService.normalize(REQUEST.repositoryUrl()),"Java","main",new ObjectMapper().readTree(TREE.replace("\"truncated\":false","\"truncated\":true")),"COMPLETE");
        assertEquals("PARTIAL",r.treeStatus());assertNull(r.evidenceCoverage());assertEquals("NOT_ASSESSED",r.assessments().get(6).status());
    }
    @Test void refreshUsesBudgetAndUpstreamRestrictionBlocksRetry(){
        var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();var service=new PublicRepositoryEvidenceService(budget,new ObjectMapper(),builder.build());
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo")).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertEquals(429,assertThrows(ResponseStatusException.class,()->service.analyze(REQUEST)).getStatusCode().value());
        assertEquals(429,assertThrows(ResponseStatusException.class,()->service.analyze(new PublicRepositoryEvidenceService.Request(REQUEST.repositoryUrl(),true))).getStatusCode().value());verify(budget,times(1)).reserve();server.verify();
    }

    @Test void redirectDoesNotFetchLocation(){
        var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();var service=new PublicRepositoryEvidenceService(budget,new ObjectMapper(),builder.build());
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo")).andRespond(withStatus(HttpStatus.MOVED_PERMANENTLY).location(java.net.URI.create("https://example.test/unsafe")));
        assertEquals(502,assertThrows(ResponseStatusException.class,()->service.analyze(REQUEST)).getStatusCode().value());verify(budget,times(1)).reserve();server.verify();
    }
    @Test void oversizedTreeReturnsNoCoverage(){
        var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();var service=new PublicRepositoryEvidenceService(budget,new ObjectMapper(),builder.build());
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo")).andRespond(withSuccess(META,MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/trees/main?recursive=1")).andRespond(withSuccess(" ".repeat(2*1024*1024+1),MediaType.APPLICATION_JSON));
        var r=service.analyze(REQUEST);assertEquals("TOO_LARGE",r.treeStatus());assertNull(r.evidenceCoverage());assertTrue(r.assessments().stream().allMatch(a->a.status().equals("NOT_ASSESSED")));server.verify();
    }
}

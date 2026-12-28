package com.careeros.careeros_backend.service;
import tools.jackson.databind.ObjectMapper;
import java.util.List;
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
        var report=service.analyze(REQUEST);assertEquals(4,report.observedSignals());assertNull(report.evidenceCoverage());assertEquals(5,report.inspectedEntries());assertEquals("NOT_ASSESSED",report.assessments().get(7).status());
        assertEquals("NOT_ASSESSED",report.assessments().get(6).status());assertFalse(report.cacheHit());assertTrue(service.analyze(REQUEST).cacheHit());verify(budget,times(2)).reserve();server.verify();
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
    @Test void specificFrameworkSignalsAreLimitedToConfigurationFilenames() throws Exception {
        String tree="{\"truncated\":false,\"tree\":[{\"path\":\"package.json\",\"type\":\"blob\",\"mode\":\"100644\"},{\"path\":\"vite.config.ts\",\"type\":\"blob\",\"mode\":\"100644\"}]}";
        var r=PublicRepositoryEvidenceService.report(PublicRepositoryEvidenceService.normalize(REQUEST.repositoryUrl()),"JavaScript","main",new ObjectMapper().readTree(tree),"COMPLETE");
        assertTrue(r.stackSignals().contains("JavaScript ecosystem manifest"));
        assertTrue(r.stackSignals().contains("Vite configuration filename"));
        assertTrue(r.stackSignals().stream().noneMatch(x->x.contains("React")));
    }
    private static String blobJson(ObjectMapper mapper,byte[] bytes,String sha) throws Exception{
        return mapper.writeValueAsString(java.util.Map.of("sha",sha,"size",bytes.length,"encoding","base64","content",java.util.Base64.getEncoder().encodeToString(bytes)));
    }
    private static String manifestTree(ObjectMapper mapper,byte[] bytes,String sha) throws Exception{
        return mapper.writeValueAsString(java.util.Map.of("truncated",false,"tree",List.of(
            java.util.Map.of("path","pom.xml","type","blob","mode","100644","size",bytes.length,"sha",sha),
            java.util.Map.of("path","src/test/java/FictionalTest.java","type","blob","mode","100644"),
            java.util.Map.of("path","README.md","type","blob","mode","100644"),
            java.util.Map.of("path","untrusted/secret.txt","type","blob","mode","100644","size",bytes.length,"sha",sha))));
    }
    @Test void publicManifestUsesExactTreeBlobShaAndPersistsOnlyRecognizedLabels() throws Exception {
        var mapper=new ObjectMapper();byte[] bytes=("<project><dependencies><dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-web</artifactId></dependency></dependencies><properties><private>SECRET_FIXTURE</private></properties></project>").getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String sha=PublicRepositoryEvidenceService.gitBlobSha(bytes);
        var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo")).andRespond(withSuccess(META,MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/trees/main?recursive=1")).andRespond(withSuccess(manifestTree(mapper,bytes,sha),MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/blobs/"+sha)).andExpect(headerDoesNotExist("Authorization")).andRespond(withSuccess(blobJson(mapper,bytes,sha),MediaType.APPLICATION_JSON));
        var svc=new PublicRepositoryEvidenceService(budget,mapper,builder.build());var report=svc.analyze(REQUEST);
        assertEquals("CHECKED_SELECTED",report.manifestStatus());assertEquals(List.of("pom.xml"),report.manifestFiles());
        assertEquals(List.of("Spring Boot Web / MVC starter — pom.xml"),report.dependencySignals());
        assertTrue(report.fileIndicators().contains("src/test/ path"));assertFalse(report.toString().contains("SECRET_FIXTURE"));assertFalse(report.toString().contains("secret.txt"));
        assertEquals(report.dependencySignals(),svc.analyze(REQUEST).dependencySignals());verify(budget,times(3)).reserve();server.verify();
    }
    @Test void manifestRateLimitKeepsTreeAndNoFabricatedDependencies() throws Exception {
        var mapper=new ObjectMapper();byte[] bytes="{}".getBytes(java.nio.charset.StandardCharsets.UTF_8);String sha=PublicRepositoryEvidenceService.gitBlobSha(bytes);
        var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo")).andRespond(withSuccess(META,MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/trees/main?recursive=1")).andRespond(withSuccess(manifestTree(mapper,bytes,sha),MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/blobs/"+sha)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        var svc=new PublicRepositoryEvidenceService(budget,mapper,builder.build());var report=svc.analyze(REQUEST);
        assertEquals("COMPLETE",report.treeStatus());assertEquals("RATE_LIMITED",report.manifestStatus());assertTrue(report.dependencySignals().isEmpty());assertTrue(report.manifestFiles().isEmpty());
        assertTrue(report.assessments().stream().anyMatch(x->x.category().equals("Testing")&&x.status().equals("OBSERVED")));
        verify(budget,times(3)).reserve();server.verify();
    }
    @Test void disallowedPathsSymlinksOversizeAndInvalidBlobShaNeverFetched() throws Exception {
        var mapper=new ObjectMapper();var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
        String sha="a".repeat(40);
        String tree=mapper.writeValueAsString(java.util.Map.of("truncated",false,"tree",List.of(
            java.util.Map.of("path","pom.xml","type","blob","mode","120000","sha",sha,"size",20),
            java.util.Map.of("path","frontend/package.json","type","blob","mode","100644","sha",sha,"size",PublicManifestInspector.MAX_BYTES+1),
            java.util.Map.of("path","requirements.txt","type","blob","mode","100644","sha","https://example.invalid","size",20),
            java.util.Map.of("path","private/pom.xml","type","blob","mode","100644","sha",sha,"size",20))));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo")).andRespond(withSuccess(META,MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/trees/main?recursive=1")).andRespond(withSuccess(tree,MediaType.APPLICATION_JSON));
        var report=new PublicRepositoryEvidenceService(budget,mapper,builder.build()).analyze(REQUEST);
        assertEquals("PARTIAL",report.manifestStatus());assertTrue(report.dependencySignals().isEmpty());verify(budget,times(2)).reserve();server.verify();
    }
    @Test void boundedManifestCountAndContentMismatchArePartialRatherThanInvented() throws Exception {
        var mapper=new ObjectMapper();var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
        byte[] pom="<project/>".getBytes(java.nio.charset.StandardCharsets.UTF_8),js="{}".getBytes(java.nio.charset.StandardCharsets.UTF_8),py="pytest".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String psha=PublicRepositoryEvidenceService.gitBlobSha(pom),jsha=PublicRepositoryEvidenceService.gitBlobSha(js),ysha=PublicRepositoryEvidenceService.gitBlobSha(py);
        String tree=mapper.writeValueAsString(java.util.Map.of("truncated",false,"tree",List.of(
            java.util.Map.of("path","pom.xml","type","blob","mode","100644","sha",psha,"size",pom.length),
            java.util.Map.of("path","package.json","type","blob","mode","100644","sha",jsha,"size",js.length),
            java.util.Map.of("path","requirements.txt","type","blob","mode","100644","sha",ysha,"size",py.length),
            java.util.Map.of("path","backend/pom.xml","type","blob","mode","100644","sha",psha,"size",pom.length))));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo")).andRespond(withSuccess(META,MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/trees/main?recursive=1")).andRespond(withSuccess(tree,MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/blobs/"+psha)).andRespond(withSuccess(blobJson(mapper,pom,psha),MediaType.APPLICATION_JSON));
        // Same length, wrong content digest: don't parse or label this blob.
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/blobs/"+jsha)).andRespond(withSuccess(blobJson(mapper,"[]".getBytes(java.nio.charset.StandardCharsets.UTF_8),jsha),MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/blobs/"+ysha)).andRespond(withSuccess(blobJson(mapper,py,ysha),MediaType.APPLICATION_JSON));
        var report=new PublicRepositoryEvidenceService(budget,mapper,builder.build()).analyze(REQUEST);
        assertEquals("PARTIAL",report.manifestStatus());assertEquals(List.of("pom.xml","requirements.txt"),report.manifestFiles());
        assertEquals(List.of("pytest — requirements.txt"),report.dependencySignals());verify(budget,times(5)).reserve();server.verify();
    }
    private static String sourceTree(ObjectMapper mapper,byte[] impl,byte[] test) throws Exception {
        return mapper.writeValueAsString(java.util.Map.of("truncated",false,"tree",List.of(
            java.util.Map.of("path","src/main/java/demo/OwnerController.java","type","blob","mode","100644","sha",PublicRepositoryEvidenceService.gitBlobSha(impl),"size",impl.length),
            java.util.Map.of("path","src/test/java/demo/OwnerControllerTests.java","type","blob","mode","100644","sha",PublicRepositoryEvidenceService.gitBlobSha(test),"size",test.length),
            java.util.Map.of("path","src/main/java/demo/Secrets.java","type","blob","mode","100644","sha",PublicRepositoryEvidenceService.gitBlobSha(impl),"size",impl.length),
            java.util.Map.of("path","README.md","type","blob","mode","100644"))));
    }
    @Test void explicitSourceConsentUsesSeparateCacheAndOnlySafeSelectedBlobShas() throws Exception {
        var mapper=new ObjectMapper();var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
        byte[] impl="@Controller class OwnerController { @GetMapping public String owner() { return \"SECRET_LITERAL\"; } }".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] test="@Test void works(){ assertEquals(1,1); }".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String tree=sourceTree(mapper,impl,test),implSha=PublicRepositoryEvidenceService.gitBlobSha(impl),testSha=PublicRepositoryEvidenceService.gitBlobSha(test);
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo")).andRespond(withSuccess(META,MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/trees/main?recursive=1")).andRespond(withSuccess(tree,MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo")).andRespond(withSuccess(META,MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/trees/main?recursive=1")).andRespond(withSuccess(tree,MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/blobs/"+implSha)).andExpect(headerDoesNotExist("Authorization")).andRespond(withSuccess(blobJson(mapper,impl,implSha),MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/blobs/"+testSha)).andRespond(withSuccess(blobJson(mapper,test,testSha),MediaType.APPLICATION_JSON));
        var svc=new PublicRepositoryEvidenceService(budget,mapper,builder.build());
        assertEquals("NOT_REQUESTED",svc.analyze(REQUEST).sourceStatus());
        var explicit=new PublicRepositoryEvidenceService.Request(REQUEST.repositoryUrl(),false,"fixture",true);
        var result=svc.analyze(explicit);
        assertEquals("CHECKED_SAMPLE",result.sourceStatus());assertEquals(2,result.sourceCandidates());assertNull(result.archiveCoverage());
        assertEquals(1,result.sourceImplementationCount());assertEquals(1,result.sourceTestCount());
        assertTrue(result.sourceIndicators().containsAll(List.of("JAVA_WEB_HANDLER","JAVA_TEST_ASSERTION")));
        assertFalse(result.toString().contains("SECRET_LITERAL"));assertFalse(result.toString().contains("OwnerController.java"));
        assertEquals("NOT_REQUESTED",svc.analyze(REQUEST).sourceStatus());assertTrue(svc.analyze(explicit).cacheHit());
        verify(budget,times(6)).reserve();server.verify();
    }
    @Test void sourceRateLimitKeepsObservedImplementationAndDoesNotInventTests() throws Exception {
        var mapper=new ObjectMapper();var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
        byte[] impl="@Controller class OwnerController { @GetMapping public String owner() { return \"x\"; } }".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] test="@Test void works(){ assertEquals(1,1); }".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String isha=PublicRepositoryEvidenceService.gitBlobSha(impl),tsha=PublicRepositoryEvidenceService.gitBlobSha(test);
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo")).andRespond(withSuccess(META,MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/trees/main?recursive=1")).andRespond(withSuccess(sourceTree(mapper,impl,test),MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/blobs/"+isha)).andRespond(withSuccess(blobJson(mapper,impl,isha),MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/blobs/"+tsha)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        var result=new PublicRepositoryEvidenceService(budget,mapper,builder.build()).analyze(new PublicRepositoryEvidenceService.Request(REQUEST.repositoryUrl(),false,null,true));
        assertEquals("RATE_LIMITED",result.sourceStatus());assertEquals(1,result.sourceImplementationCount());assertEquals(0,result.sourceTestCount());
        assertTrue(result.sourceIndicators().contains("JAVA_WEB_HANDLER"));assertFalse(result.sourceIndicators().contains("JAVA_TEST_ASSERTION"));
        verify(budget,times(4)).reserve();server.verify();
    }
    @Test void sourceSamplingIsCappedAndDoesNotFetchSymlinksOrOversize() throws Exception {
        var mapper=new ObjectMapper();var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
        var rows=new java.util.ArrayList<java.util.Map<String,Object>>();var samples=new java.util.ArrayList<byte[]>();
        for(int n=0;n<6;n++){
            byte[] bytes=("def task_"+n+"():\n    return "+n).getBytes(java.nio.charset.StandardCharsets.UTF_8);samples.add(bytes);
            rows.add(java.util.Map.of("path","src/a"+n+".py","type","blob","mode","100644","sha",PublicRepositoryEvidenceService.gitBlobSha(bytes),"size",bytes.length));
        }
        rows.add(java.util.Map.of("path","src/symlink.py","type","blob","mode","120000","sha","a".repeat(40),"size",10));
        rows.add(java.util.Map.of("path","src/large.py","type","blob","mode","100644","sha","b".repeat(40),"size",PublicSourceInspector.MAX_BYTES+1));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo")).andRespond(withSuccess(META,MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/trees/main?recursive=1")).andRespond(withSuccess(mapper.writeValueAsString(java.util.Map.of("truncated",false,"tree",rows)),MediaType.APPLICATION_JSON));
        for(byte[] bytes:samples.subList(0,5)){String sha=PublicRepositoryEvidenceService.gitBlobSha(bytes);server.expect(requestTo("https://api.github.com/repos/fakeowner/fakerepo/git/blobs/"+sha)).andRespond(withSuccess(blobJson(mapper,bytes,sha),MediaType.APPLICATION_JSON));}
        var result=new PublicRepositoryEvidenceService(budget,mapper,builder.build()).analyze(new PublicRepositoryEvidenceService.Request(REQUEST.repositoryUrl(),false,null,true));
        assertEquals("PARTIAL",result.sourceStatus());assertEquals(6,result.sourceCandidates());assertEquals(5,result.sourceImplementationCount());assertEquals(List.of("PY_IMPLEMENTATION"),result.sourceIndicators());
        verify(budget,times(7)).reserve();server.verify();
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
    @Test void explicitArchiveChecksPinnedCommitWithoutCredentials() throws Exception {
        var mapper=new ObjectMapper();String commit="a".repeat(40),treeSha="b".repeat(40),path="src/main/java/A.java";
        byte[] code="class A { public int add(int x) { return x+1; } }".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String tree=mapper.writeValueAsString(java.util.Map.of("sha",treeSha,"truncated",false,"tree",List.of(java.util.Map.of("path",path,"type","blob","mode","100644","size",code.length,"sha",PublicRepositoryEvidenceService.gitBlobSha(code)))));
        byte[] zip=PublicArchiveInspectorTest.zip(java.util.Map.of("fakeowner-fakerepo-aaaaaaa/"+path,code));
        var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
        String root="https://api.github.com/repos/fakeowner/fakerepo",download="https://codeload.github.com/fakeowner/fakerepo/legacy.zip/"+commit;
        server.expect(requestTo(root)).andRespond(withSuccess(META,MediaType.APPLICATION_JSON));
        server.expect(requestTo(root+"/git/ref/heads/main")).andRespond(withSuccess(mapper.writeValueAsString(java.util.Map.of("ref","refs/heads/main","object",java.util.Map.of("type","commit","sha",commit))),MediaType.APPLICATION_JSON));
        server.expect(requestTo(root+"/git/commits/"+commit)).andRespond(withSuccess(mapper.writeValueAsString(java.util.Map.of("sha",commit,"tree",java.util.Map.of("sha",treeSha))),MediaType.APPLICATION_JSON));
        server.expect(requestTo(root+"/git/trees/"+treeSha+"?recursive=1")).andRespond(withSuccess(tree,MediaType.APPLICATION_JSON));
        server.expect(requestTo(root+"/zipball/"+commit)).andExpect(headerDoesNotExist("Authorization")).andRespond(withStatus(HttpStatus.FOUND).location(java.net.URI.create(download)));
        server.expect(requestTo(download)).andExpect(headerDoesNotExist("Authorization")).andRespond(withSuccess(zip,MediaType.APPLICATION_OCTET_STREAM));
        var svc=new PublicRepositoryEvidenceService(budget,mapper,builder.build());
        var request=new PublicRepositoryEvidenceService.Request("https://github.com/fakeowner/fakerepo",false,null,true,true);
        var result=svc.analyze(request);assertEquals("CHECKED_ARCHIVE",result.sourceStatus());assertEquals(1,result.archiveCoverage().meaningfulImplementation());assertEquals(commit,result.archiveCoverage().commitSha());assertEquals(1,result.sourceImplementationCount());assertEquals(new PublicRepositoryEvidenceService.ScopeCoverage(1,1,1,0,0,0,0,0,0,0,0,0),result.archiveCoverage().scopeCoverage());assertTrue(svc.analyze(request).cacheHit());assertEquals(result.archiveCoverage().scopeCoverage(),svc.analyze(request).archiveCoverage().scopeCoverage());verify(budget,times(6)).reserve();server.verify();
    }
    @Test void pinnedTreeWithNoEligibleSourceDoesNotDownloadOrClaimSourceChecked() throws Exception {
        var mapper=new ObjectMapper();String commit="a".repeat(40),treeSha="b".repeat(40),blob="c".repeat(40);
        String tree=mapper.writeValueAsString(java.util.Map.of("sha",treeSha,"truncated",false,"tree",List.of(java.util.Map.of("path","catalog/settings.py","type","blob","mode","100644","size",12,"sha",blob))));
        var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
        String root="https://api.github.com/repos/fakeowner/fakerepo";
        server.expect(requestTo(root)).andRespond(withSuccess(META,MediaType.APPLICATION_JSON));
        server.expect(requestTo(root+"/git/ref/heads/main")).andRespond(withSuccess(mapper.writeValueAsString(java.util.Map.of("ref","refs/heads/main","object",java.util.Map.of("type","commit","sha",commit))),MediaType.APPLICATION_JSON));
        server.expect(requestTo(root+"/git/commits/"+commit)).andRespond(withSuccess(mapper.writeValueAsString(java.util.Map.of("sha",commit,"tree",java.util.Map.of("sha",treeSha))),MediaType.APPLICATION_JSON));
        server.expect(requestTo(root+"/git/trees/"+treeSha+"?recursive=1")).andRespond(withSuccess(tree,MediaType.APPLICATION_JSON));
        var svc=new PublicRepositoryEvidenceService(budget,mapper,builder.build());
        var result=svc.analyze(new PublicRepositoryEvidenceService.Request("https://github.com/fakeowner/fakerepo",false,null,true,true));
        assertEquals("NO_SUPPORTED_SOURCE",result.sourceStatus());assertEquals(0,result.sourceCandidates());assertEquals(0,result.sourceImplementationCount());assertTrue(result.sourceIndicators().isEmpty());assertEquals(new PublicRepositoryEvidenceService.ScopeCoverage(1,0,0,0,1,0,0,0,0,0,0,0),result.archiveCoverage().scopeCoverage());verify(budget,times(4)).reserve();server.verify();
    }
    @Test void explicitArchiveWithReadmeAndNoSourceUsesExistingBoundedCallsAndNoRatingSignals() throws Exception {
        var mapper=new ObjectMapper();String commit="a".repeat(40),treeSha="b".repeat(40),path="README.md";
        byte[] docs="# Fictional project\nThis project demonstrates a simple fictional learning workflow.\n## Usage\nRun with fictional inputs only.".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String tree=mapper.writeValueAsString(java.util.Map.of("sha",treeSha,"truncated",false,"tree",List.of(java.util.Map.of("path",path,"type","blob","mode","100644","size",docs.length,"sha",PublicRepositoryEvidenceService.gitBlobSha(docs)))));
        byte[] zip=PublicArchiveInspectorTest.zip(java.util.Map.of("fakeowner-fakerepo-aaaaaaa/"+path,docs));
        var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
        String root="https://api.github.com/repos/fakeowner/fakerepo",download="https://codeload.github.com/fakeowner/fakerepo/legacy.zip/"+commit;
        server.expect(requestTo(root)).andRespond(withSuccess(META,MediaType.APPLICATION_JSON));
        server.expect(requestTo(root+"/git/ref/heads/main")).andRespond(withSuccess(mapper.writeValueAsString(java.util.Map.of("ref","refs/heads/main","object",java.util.Map.of("type","commit","sha",commit))),MediaType.APPLICATION_JSON));
        server.expect(requestTo(root+"/git/commits/"+commit)).andRespond(withSuccess(mapper.writeValueAsString(java.util.Map.of("sha",commit,"tree",java.util.Map.of("sha",treeSha))),MediaType.APPLICATION_JSON));
        server.expect(requestTo(root+"/git/trees/"+treeSha+"?recursive=1")).andRespond(withSuccess(tree,MediaType.APPLICATION_JSON));
        server.expect(requestTo(root+"/zipball/"+commit)).andExpect(headerDoesNotExist("Authorization")).andRespond(withStatus(HttpStatus.FOUND).location(java.net.URI.create(download)));
        server.expect(requestTo(download)).andExpect(headerDoesNotExist("Authorization")).andRespond(withSuccess(zip,MediaType.APPLICATION_OCTET_STREAM));
        var svc=new PublicRepositoryEvidenceService(budget,mapper,builder.build());
        var result=svc.analyze(new PublicRepositoryEvidenceService.Request("https://github.com/fakeowner/fakerepo",false,null,true,true));
        assertEquals("NO_SUPPORTED_SOURCE",result.sourceStatus());assertEquals(0,result.sourceImplementationCount());assertEquals("CHECKED",result.archiveCoverage().readmeStatus());assertTrue(result.archiveCoverage().readmeSignals().contains("USAGE"));assertTrue(result.sourceIndicators().isEmpty());
        assertFalse(result.toString().contains("fictional inputs only"));verify(budget,times(6)).reserve();server.verify();
    }

    @Test void fastApiArchiveRecognizesPackageLayersTomlAndTestsWithoutProjectGrade()throws Exception{
        var mapper=new ObjectMapper();String commit="a".repeat(40),treeSha="b".repeat(40);
        var files=new java.util.LinkedHashMap<String,byte[]>();
        java.util.function.BiConsumer<String,String> put=(path,body)->files.put(path,body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        put.accept("pyproject.toml","""
            [tool.poetry.dependencies]
            python = "^3.12"
            fastapi = {extras = ["all"], version = "^0.115"}
            sqlalchemy = "^2.0"
            sqlmodel = "^0.0.20"
            alembic = "^1.13"
            opentelemetry-sdk = "^1.25"
            [dependency-groups]
            test = ["pytest (>=8.0,<9.0)", "httpx>=0.27"]
            """);
        put.accept("conduit/api/routes/articles.py","""
            from fastapi import APIRouter, Depends, HTTPException
            router = APIRouter()
            @router.get("/articles")
            async def list_articles(
                limit: int,
                service = Depends(get_service),
            ):
                if limit < 1:
                    raise HTTPException(status_code=400)
                return await service.list_articles(limit)
            """);
        put.accept("conduit/services/articles.py","""
            from sqlmodel import select, Session
            def list_articles(
                session: Session,
                limit: int,
            ):
                return session.exec(select(Article).limit(limit)).all()
            """);
        put.accept("conduit/models.py","""
            from sqlmodel import SQLModel, Field
            class Article(SQLModel, table=True):
                id: int = Field(primary_key=True)
                title: str
            """);
        put.accept("conduit/schemas/articles.py","""
            from pydantic import BaseModel, Field
            class ArticleRead(BaseModel):
                title: str = Field(min_length=1)
            """);
        put.accept("tests/test_articles.py","""
            import pytest
            @pytest.mark.anyio
            async def test_list(
                client,
            ):
                response = await client.get("/articles")
                assert response.status_code == 200
                assert response.json() is not None
            """);
        put.accept("README.md","# Fictional API\nThis project illustrates a fictional API and sample data workflows.\n## Setup\nRun local setup with sample records.");
        put.accept(".pre-commit-config.yaml","untrusted fixture");
        put.accept(".github/workflows/ci.yml","untrusted fixture");
        put.accept("docker-compose.yaml","untrusted fixture");
        put.accept("etc/otel-collector.yml","untrusted fixture");
        put.accept(".env.local","PRIVATE_FIXTURE_DO_NOT_RETAIN");
        var rows=new java.util.ArrayList<java.util.Map<String,Object>>();
        var archiveFiles=new java.util.LinkedHashMap<String,byte[]>();
        for(var entry:files.entrySet()){
            rows.add(java.util.Map.of("path",entry.getKey(),"type","blob","mode","100644","size",entry.getValue().length,"sha",PublicRepositoryEvidenceService.gitBlobSha(entry.getValue())));
            archiveFiles.put("fakeowner-fakerepo-aaaaaaa/"+entry.getKey(),entry.getValue());
        }
        String tree=mapper.writeValueAsString(java.util.Map.of("sha",treeSha,"truncated",false,"tree",rows));
        byte[] manifest=files.get("pyproject.toml");String manifestSha=PublicRepositoryEvidenceService.gitBlobSha(manifest);
        var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
        String root="https://api.github.com/repos/fakeowner/fakerepo",download="https://codeload.github.com/fakeowner/fakerepo/legacy.zip/"+commit;
        server.expect(requestTo(root)).andRespond(withSuccess(META.replace("Java","Python"),MediaType.APPLICATION_JSON));
        server.expect(requestTo(root+"/git/ref/heads/main")).andRespond(withSuccess(mapper.writeValueAsString(java.util.Map.of("ref","refs/heads/main","object",java.util.Map.of("type","commit","sha",commit))),MediaType.APPLICATION_JSON));
        server.expect(requestTo(root+"/git/commits/"+commit)).andRespond(withSuccess(mapper.writeValueAsString(java.util.Map.of("sha",commit,"tree",java.util.Map.of("sha",treeSha))),MediaType.APPLICATION_JSON));
        server.expect(requestTo(root+"/git/trees/"+treeSha+"?recursive=1")).andRespond(withSuccess(tree,MediaType.APPLICATION_JSON));
        server.expect(requestTo(root+"/git/blobs/"+manifestSha)).andExpect(headerDoesNotExist("Authorization")).andRespond(withSuccess(blobJson(mapper,manifest,manifestSha),MediaType.APPLICATION_JSON));
        server.expect(requestTo(root+"/zipball/"+commit)).andExpect(headerDoesNotExist("Authorization")).andRespond(withStatus(HttpStatus.FOUND).location(java.net.URI.create(download)));
        server.expect(requestTo(download)).andExpect(headerDoesNotExist("Authorization")).andRespond(withSuccess(PublicArchiveInspectorTest.zip(archiveFiles),MediaType.APPLICATION_OCTET_STREAM));
        var svc=new PublicRepositoryEvidenceService(budget,mapper,builder.build());
        var result=svc.analyze(new PublicRepositoryEvidenceService.Request(REQUEST.repositoryUrl(),false,null,true,true));
        assertNull(result.evidenceCoverage());assertEquals("CHECKED_SELECTED",result.manifestStatus());assertEquals(List.of("pyproject.toml"),result.manifestFiles());
        for(String label:List.of("FastAPI","SQLAlchemy","SQLModel","pytest","Alembic"))
            assertTrue(result.dependencySignals().stream().anyMatch(x->x.startsWith(label+" — ")),label);
        assertEquals("CHECKED_ARCHIVE",result.sourceStatus());
        assertTrue(result.archiveCoverage().meaningfulImplementation()>=2);assertTrue(result.archiveCoverage().meaningfulTests()>=1);
        assertTrue(result.sourceIndicators().containsAll(List.of("PY_FASTAPI_ROUTE","PY_PYDANTIC_SCHEMA","PY_TEST_ASSERTION","PY_PERSISTENCE")),result.sourceIndicators().toString());
        assertTrue(result.fileIndicators().containsAll(List.of("Reviewed API/route module path","Reviewed service module path","Reviewed model/schema module path","docker-compose.yaml",".pre-commit-config.yaml")));
        assertTrue(result.assessments().stream().anyMatch(x->x.category().equals("Architecture / structure")&&x.status().equals("OBSERVED")));
        assertTrue(result.assessments().stream().anyMatch(x->x.category().equals("Deployment")&&x.status().equals("OBSERVED")));
        assertTrue(result.assessments().stream().anyMatch(x->x.category().equals("Security practice")&&x.status().equals("NOT_ASSESSED")));
        assertFalse(result.toString().contains("PRIVATE_FIXTURE"));assertFalse(result.toString().contains("/articles"));verify(budget,times(7)).reserve();server.verify();
    }
    @Test void completeTreeAbsenceOfHeuristicCueIsUnknownNotProjectWeakness()throws Exception{
        var mapper=new ObjectMapper();
        var r=PublicRepositoryEvidenceService.report(PublicRepositoryEvidenceService.normalize(REQUEST.repositoryUrl()),"Python","main",
            mapper.readTree("{\"truncated\":false,\"tree\":[{\"path\":\"project/custom.py\",\"type\":\"blob\",\"mode\":\"100644\"}]}"),"COMPLETE");
        assertNull(r.evidenceCoverage());
        assertTrue(r.assessments().stream().filter(x->!x.category().equals("Documentation")).noneMatch(x->x.status().equals("NOT_FOUND")));
        assertTrue(r.assessments().stream().anyMatch(x->x.category().equals("Documentation")&&x.status().equals("NOT_FOUND")));
    }

    @Test void pinnedTreeRegularScopeExcludesDirectoriesSymlinksAndSubmodulesAndUnknownTreeHasNoScope() throws Exception {
        var mapper=new ObjectMapper();String commit="a".repeat(40),treeSha="b".repeat(40),blob="c".repeat(40);
        var rows=List.of(
            java.util.Map.of("path","app","type","tree","mode","040000","sha",blob),
            java.util.Map.of("path","app/main.py","type","blob","mode","100755","sha",blob,"size",12),
            java.util.Map.of("path","app/link.py","type","blob","mode","120000","sha",blob,"size",12),
            java.util.Map.of("path","module","type","commit","mode","160000","sha",blob));
        for(boolean truncated:List.of(false,true)){
            String tree=mapper.writeValueAsString(java.util.Map.of("sha",treeSha,"truncated",truncated,"tree",rows));
            var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
            String root="https://api.github.com/repos/fakeowner/fakerepo";
            server.expect(requestTo(root)).andRespond(withSuccess(META,MediaType.APPLICATION_JSON));
            server.expect(requestTo(root+"/git/ref/heads/main")).andRespond(withSuccess(mapper.writeValueAsString(java.util.Map.of("ref","refs/heads/main","object",java.util.Map.of("type","commit","sha",commit))),MediaType.APPLICATION_JSON));
            server.expect(requestTo(root+"/git/commits/"+commit)).andRespond(withSuccess(mapper.writeValueAsString(java.util.Map.of("sha",commit,"tree",java.util.Map.of("sha",treeSha))),MediaType.APPLICATION_JSON));
            server.expect(requestTo(root+"/git/trees/"+treeSha+"?recursive=1")).andRespond(withSuccess(tree,MediaType.APPLICATION_JSON));
            var svc=new PublicRepositoryEvidenceService(budget,mapper,builder.build());
            var result=svc.analyze(new PublicRepositoryEvidenceService.Request(REQUEST.repositoryUrl(),false,null,true,true));
            assertEquals(truncated?"TREE_UNAVAILABLE":"ARCHIVE_UNAVAILABLE",result.sourceStatus());
            if(truncated)assertNull(result.archiveCoverage().scopeCoverage());
            else assertEquals(new PublicRepositoryEvidenceService.ScopeCoverage(1,1,0,0,0,0,0,0,0,0,0,1),result.archiveCoverage().scopeCoverage());
            verify(budget,times(4)).reserve();server.verify();
        }
    }

    @Test void classicBrowserGameWithNoManifestHasActualSourceCoverageAndRateLimitDoesNotInventReview()throws Exception{
        var mapper=new ObjectMapper();String commit="a".repeat(40),treeSha="b".repeat(40);
        var files=new java.util.LinkedHashMap<String,byte[]>();
        java.util.function.BiConsumer<String,String> put=(path,body)->files.put(path,body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        put.accept("js/game_manager.js","""
            function FictionalGame(size){ this.size = size; this.score = 0; }
            FictionalGame.prototype.move = function(value){ this.score += value; this.draw.update(this.score); };
            """);
        put.accept("js/grid.js","""
            function FictionalGrid(size){this.size = size;}
            FictionalGrid.prototype.withinBounds = function(cell){ return cell.x >= 0 && cell.x < this.size; };
            """);
        put.accept("js/html_actuator.js","var render = function(model){ document.createElement(model.tag); };");
        put.accept("js/animframe_polyfill.js","window.requestAnimationFrame = function(callback){ window.setTimeout(callback,16); };");
        put.accept("js/vendor/library.js","function external(){return 1;}");
        put.accept("style/main.css","body {display: block;}");
        put.accept("index.html","<html><script src='js/game_manager.js'></script></html>");
        put.accept("README.md","## Fictional browser game");
        var rows=new java.util.ArrayList<java.util.Map<String,Object>>();
        var archiveFiles=new java.util.LinkedHashMap<String,byte[]>();
        for(var entry:files.entrySet()){
            rows.add(java.util.Map.of("path",entry.getKey(),"type","blob","mode","100644","size",entry.getValue().length,"sha",PublicRepositoryEvidenceService.gitBlobSha(entry.getValue())));
            archiveFiles.put("fakeowner-fakerepo-aaaaaaa/"+entry.getKey(),entry.getValue());
        }
        String tree=mapper.writeValueAsString(java.util.Map.of("sha",treeSha,"truncated",false,"tree",rows));
        for(boolean rateLimited:List.of(false,true)){
            var budget=mock(GitHubEvidenceBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
            String root="https://api.github.com/repos/fakeowner/fakerepo",download="https://codeload.github.com/fakeowner/fakerepo/legacy.zip/"+commit;
            server.expect(requestTo(root)).andRespond(withSuccess(META.replace("Java","JavaScript"),MediaType.APPLICATION_JSON));
            server.expect(requestTo(root+"/git/ref/heads/main")).andRespond(withSuccess(mapper.writeValueAsString(java.util.Map.of("ref","refs/heads/main","object",java.util.Map.of("type","commit","sha",commit))),MediaType.APPLICATION_JSON));
            server.expect(requestTo(root+"/git/commits/"+commit)).andRespond(withSuccess(mapper.writeValueAsString(java.util.Map.of("sha",commit,"tree",java.util.Map.of("sha",treeSha))),MediaType.APPLICATION_JSON));
            server.expect(requestTo(root+"/git/trees/"+treeSha+"?recursive=1")).andRespond(withSuccess(tree,MediaType.APPLICATION_JSON));
            if(rateLimited)server.expect(requestTo(root+"/zipball/"+commit)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
            else{
                server.expect(requestTo(root+"/zipball/"+commit)).andExpect(headerDoesNotExist("Authorization")).andRespond(withStatus(HttpStatus.FOUND).location(java.net.URI.create(download)));
                server.expect(requestTo(download)).andExpect(headerDoesNotExist("Authorization")).andRespond(withSuccess(PublicArchiveInspectorTest.zip(archiveFiles),MediaType.APPLICATION_OCTET_STREAM));
            }
            var svc=new PublicRepositoryEvidenceService(budget,mapper,builder.build());
            var result=svc.analyze(new PublicRepositoryEvidenceService.Request(REQUEST.repositoryUrl(),false,null,true,true));
            assertEquals(rateLimited?"RATE_LIMITED":"CHECKED_ARCHIVE",result.sourceStatus());
            assertTrue(result.manifestFiles().isEmpty());assertEquals(3,result.sourceCandidates());
            assertEquals(rateLimited?0:3,result.sourceImplementationCount());assertEquals(rateLimited?0:3,result.archiveCoverage().meaningfulImplementation());
            if(!rateLimited)assertTrue(result.sourceIndicators().contains("JS_IMPLEMENTATION"));
            else assertTrue(result.sourceIndicators().isEmpty());
            assertEquals(new PublicRepositoryEvidenceService.ScopeCoverage(8,3,rateLimited?0:3,1,1,3,0,0,0,0,0,rateLimited?3:0),result.archiveCoverage().scopeCoverage());
            assertNull(result.evidenceCoverage());verify(budget,times(rateLimited?5:6)).reserve();server.verify();
        }
    }
}

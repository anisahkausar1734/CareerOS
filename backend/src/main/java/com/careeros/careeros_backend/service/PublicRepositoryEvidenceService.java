package com.careeros.careeros_backend.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.locks.ReentrantLock;
import java.util.*;
import java.util.function.Predicate;
import java.util.regex.Pattern;

@Service
public class PublicRepositoryEvidenceService {
    private static final int MAX_BODY=2*1024*1024, MAX_PATHS=5000, MAX_CACHE=50, MAX_MANIFESTS=3, MAX_SOURCE_FILES=5, MAX_BLOB_BODY=96*1024;
    private static final Duration TTL=Duration.ofMinutes(30);
    private static final Pattern URL=Pattern.compile("(?i)^https://github\\.com/([a-z0-9](?:[a-z0-9-]{0,38}))/([a-z0-9_.-]{1,100})/?$");
    private final GitHubEvidenceBudget budget;
    private final RestClient client;
    private final ObjectMapper mapper;
    private GitHubPublicReadCredential publicCredential=GitHubPublicReadCredential.disabled();
    @Autowired void configurePublicCredential(org.springframework.core.env.Environment env){publicCredential=GitHubPublicReadCredential.from(env);}
    void configurePublicCredential(GitHubPublicReadCredential credential){publicCredential=credential;}
    private RestClient.RequestHeadersSpec<?> apiGet(URI uri){return client.get().uri(uri).headers(headers->publicCredential.authorize(uri,headers)).header("Accept","application/vnd.github+json").header("User-Agent","CareerOS-Public-Evidence").header("X-GitHub-Api-Version","2022-11-28");}
    private HostedProviderAccess inviteAccess;
    private LocalPortfolioService invitePortfolio;
    // Accessed only under reviewLock, cleared even on exception. Never cached.
    private Request activeInviteRequest;
    @Autowired void configureInviteAccess(HostedProviderAccess access,LocalPortfolioService portfolio){this.inviteAccess=access;this.invitePortfolio=portfolio;}
    private boolean fullInvite(){return inviteAccess!=null&&inviteAccess.invite();}
    private void requireInvite(){if(fullInvite())inviteAccess.require("github");}
    private void authorizeInvite(Request request){
        if(!fullInvite())return;
        requireInvite();
        if(request==null||request.projectId()==null||request.projectId().isBlank()||invitePortfolio==null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose an owned saved project and confirm its exact public repository.");
        invitePortfolio.authorizePublicReview(com.careeros.careeros_backend.security.AccountAccess.currentEmail(),request.projectId(),request.repositoryUrl());
    }
    private record ReviewKey(Repo repo,boolean source,boolean archive){}
    private final Map<ReviewKey,Report> cache=new LinkedHashMap<>(16,.75f,true);
    private Instant cooldown=Instant.EPOCH;
    private final ReentrantLock reviewLock=new ReentrantLock();
    @Autowired public PublicRepositoryEvidenceService(GitHubEvidenceBudget budget,ObjectMapper mapper){this(budget,mapper,httpClient());}
    PublicRepositoryEvidenceService(GitHubEvidenceBudget budget,ObjectMapper mapper,RestClient client){this.budget=budget;this.mapper=mapper;this.client=client;}
    private static RestClient httpClient(){
        var factory=new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build());
        factory.setReadTimeout(Duration.ofSeconds(12));
        return RestClient.builder().requestFactory(factory).build();
    }
    public record Request(String repositoryUrl,Boolean refresh,String projectId,Boolean inspectSource,Boolean inspectArchive){
        public Request{inspectSource=Boolean.TRUE.equals(inspectSource);inspectArchive=inspectSource&&Boolean.TRUE.equals(inspectArchive);}
        public Request(String repositoryUrl,Boolean refresh,String projectId,Boolean inspectSource){this(repositoryUrl,refresh,projectId,inspectSource,false);}
        public Request(String repositoryUrl,Boolean refresh){this(repositoryUrl,refresh,null,false);}
        public Request(String repositoryUrl,Boolean refresh,String projectId){this(repositoryUrl,refresh,projectId,false);}
    }
    record Repo(String owner,String name){String url(){return "https://github.com/"+owner+"/"+name;}}
    public record Signal(String category,String status,String evidence,String action){}
    /** Exact counts only from a complete, validated, commit-pinned regular-file inventory.
     * Candidate denominator is paths; inspected count is unique successfully checked content.
     * All other candidates fall into one reason. Noncandidate counts are disjoint from candidates.
     * Null scopeCoverage means these totals were not established. */
    public record ScopeCoverage(Integer totalRegularFiles,Integer candidateSourceFiles,Integer inspectedUniqueFiles,
                                Integer skippedDependencyVendor,Integer skippedExcluded,Integer skippedUnsupported,Integer skippedEmpty,
                                Integer skippedOversize,Integer skippedDuplicate,Integer skippedCap,Integer skippedMissing,Integer skippedUnavailable){}
    public record ArchiveCoverage(String commitSha,Integer meaningfulImplementation,Integer meaningfulTests,Integer eligibleCandidates,String readmeStatus,List<String> readmeSignals,Integer readmeSections,ScopeCoverage scopeCoverage){
        public ArchiveCoverage(String commitSha,Integer meaningfulImplementation,Integer meaningfulTests,Integer eligibleCandidates){this(commitSha,meaningfulImplementation,meaningfulTests,eligibleCandidates,null,List.of(),null,null);}
        public ArchiveCoverage(String commitSha,Integer meaningfulImplementation,Integer meaningfulTests,Integer eligibleCandidates,String readmeStatus,List<String> readmeSignals,Integer readmeSections){this(commitSha,meaningfulImplementation,meaningfulTests,eligibleCandidates,readmeStatus,readmeSignals,readmeSections,null);}
        ArchiveCoverage(String commitSha,Integer meaningfulImplementation,Integer meaningfulTests,Integer eligibleCandidates,PublicReadmeInspector.Result readme){this(commitSha,meaningfulImplementation,meaningfulTests,eligibleCandidates,readme,null);}
        ArchiveCoverage(String commitSha,Integer meaningfulImplementation,Integer meaningfulTests,Integer eligibleCandidates,PublicReadmeInspector.Result readme,ScopeCoverage scope){this(commitSha,meaningfulImplementation,meaningfulTests,eligibleCandidates,readme.status(),readme.signals(),readme.sections(),scope);}
    }
    public record Report(String repositoryUrl,String repositoryName,String primaryLanguage,String defaultBranch,
                         String treeStatus,Integer observedSignals,Integer totalSignals,Integer evidenceCoverage,
                         Integer inspectedEntries,List<String> stackSignals,List<Signal> assessments,
                         List<String> strengths,List<String> improvementIdeas,List<String> resumeSuggestions,
                         String review,String version,Instant fetchedAt,Instant expiresAt,boolean cacheHit,
                         String manifestStatus,List<String> manifestFiles,List<String> dependencySignals,List<String> fileIndicators,
                         String sourceStatus,Integer sourceCandidates,Integer sourceImplementationCount,Integer sourceTestCount,List<String> sourceSampleKinds,List<String> sourceIndicators,ArchiveCoverage archiveCoverage){
        public Report(String repositoryUrl,String repositoryName,String primaryLanguage,String defaultBranch,String treeStatus,Integer observedSignals,Integer totalSignals,Integer evidenceCoverage,Integer inspectedEntries,List<String> stackSignals,List<Signal> assessments,List<String> strengths,List<String> improvementIdeas,List<String> resumeSuggestions,String review,String version,Instant fetchedAt,Instant expiresAt,boolean cacheHit,String manifestStatus,List<String> manifestFiles,List<String> dependencySignals,List<String> fileIndicators,String sourceStatus,Integer sourceCandidates,Integer sourceImplementationCount,Integer sourceTestCount,List<String> sourceSampleKinds,List<String> sourceIndicators){this(repositoryUrl,repositoryName,primaryLanguage,defaultBranch,treeStatus,observedSignals,totalSignals,evidenceCoverage,inspectedEntries,stackSignals,assessments,strengths,improvementIdeas,resumeSuggestions,review,version,fetchedAt,expiresAt,cacheHit,manifestStatus,manifestFiles,dependencySignals,fileIndicators,sourceStatus,sourceCandidates,sourceImplementationCount,sourceTestCount,sourceSampleKinds,sourceIndicators,null);}
        public Report(String repositoryUrl,String repositoryName,String primaryLanguage,String defaultBranch,
                         String treeStatus,Integer observedSignals,Integer totalSignals,Integer evidenceCoverage,
                         Integer inspectedEntries,List<String> stackSignals,List<Signal> assessments,
                         List<String> strengths,List<String> improvementIdeas,List<String> resumeSuggestions,
                         String review,String version,Instant fetchedAt,Instant expiresAt,boolean cacheHit,
                         String manifestStatus,List<String> manifestFiles,List<String> dependencySignals,List<String> fileIndicators){
            this(repositoryUrl,repositoryName,primaryLanguage,defaultBranch,treeStatus,observedSignals,totalSignals,evidenceCoverage,inspectedEntries,stackSignals,assessments,strengths,improvementIdeas,resumeSuggestions,review,version,fetchedAt,expiresAt,cacheHit,manifestStatus,manifestFiles,dependencySignals,fileIndicators,"NOT_REQUESTED",null,0,0,List.of(),List.of());
        }
        public Report(String repositoryUrl,String repositoryName,String primaryLanguage,String defaultBranch,
                         String treeStatus,Integer observedSignals,Integer totalSignals,Integer evidenceCoverage,
                         Integer inspectedEntries,List<String> stackSignals,List<Signal> assessments,
                         List<String> strengths,List<String> improvementIdeas,List<String> resumeSuggestions,
                         String review,String version,Instant fetchedAt,Instant expiresAt,boolean cacheHit){
            this(repositoryUrl,repositoryName,primaryLanguage,defaultBranch,treeStatus,observedSignals,totalSignals,evidenceCoverage,inspectedEntries,stackSignals,assessments,
                 strengths,improvementIdeas,resumeSuggestions,review,version,fetchedAt,expiresAt,cacheHit,"FILENAME_ONLY",List.of(),List.of(),List.of());
        }
    }
    private record Manifest(String path,String sha,long size){}
    private record ManifestResult(String status,List<String> files,List<String> signals){}
    private record SourceBlob(PublicSourceInspector.Candidate candidate,String sha,long size){}
    private record SourceResult(String status,Integer candidates,int implementation,int tests,List<String> kinds,List<String> indicators,ArchiveCoverage archive){
        SourceResult(String status,Integer candidates,int implementation,int tests,List<String> kinds,List<String> indicators){this(status,candidates,implementation,tests,kinds,indicators,null);}
    }
    static Repo normalize(String input){
        if(input==null||input.length()>160)throw bad();
        var m=URL.matcher(input.strip());
        if(!m.matches())throw bad();
        String owner=m.group(1).toLowerCase(Locale.ROOT),name=m.group(2).toLowerCase(Locale.ROOT);
        if(owner.endsWith("-")||owner.contains("--"))throw bad();
        if(name.endsWith(".git"))name=name.substring(0,name.length()-4);
        if(name.isBlank()||name.equals(".")||name.equals(".."))throw bad();
        return new Repo(owner,name);
    }
    private static ResponseStatusException bad(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter only a public HTTPS GitHub repository URL: https://github.com/owner/repo");}
    private static URI metadataUri(Repo r){return UriComponentsBuilder.fromUriString("https://api.github.com").pathSegment("repos",r.owner,r.name).build().encode().toUri();}
    private static URI treeUri(Repo r,String branch){return UriComponentsBuilder.fromUriString("https://api.github.com").pathSegment("repos",r.owner,r.name,"git","trees",branch).queryParam("recursive","1").build().encode().toUri();}
    private static URI blobUri(Repo r,String sha){return UriComponentsBuilder.fromUriString("https://api.github.com").pathSegment("repos",r.owner,r.name,"git","blobs",sha).build().encode().toUri();}
    public Report analyze(Request request){
        authorizeInvite(request);
        // Avoid holding an unbounded queue of web requests behind a slow public provider.
        if(!reviewLock.tryLock())throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Another public evidence review is in progress. Try again shortly.");
        try{
            if(fullInvite())activeInviteRequest=request;
            Report result=analyzeLocked(request);authorizeInvite(request);return result;
        }finally{activeInviteRequest=null;reviewLock.unlock();}
    }
    private Report analyzeLocked(Request request){
        long deadline=System.nanoTime()+Duration.ofSeconds(65).toNanos();
        Repo repo=normalize(request==null?null:request.repositoryUrl());
        boolean source=Boolean.TRUE.equals(request.inspectSource());
        boolean archive=Boolean.TRUE.equals(request.inspectArchive());
        ReviewKey key=new ReviewKey(repo,source,archive);
        cache.entrySet().removeIf(e->!e.getValue().expiresAt.isAfter(Instant.now()));
        Report existing=cache.get(key);
        if(existing!=null&&!Boolean.TRUE.equals(request.refresh()))return withCache(existing);
        if(Instant.now().isBefore(cooldown))throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"GitHub rate limit reached. Try next UTC hour.");
        JsonNode metadata=get(metadataUri(repo));
        if(!metadata.path("private").isBoolean()||metadata.path("private").asBoolean()||!"public".equals(metadata.path("visibility").asText())||
           !metadata.path("full_name").asText().equalsIgnoreCase(repo.owner+"/"+repo.name))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Public repository unavailable.");
        String branch=metadata.path("default_branch").asText("");
        // A branch name is data, never a destination or another URL. UriComponentsBuilder encodes a single segment.
        if(!branch.matches("[A-Za-z0-9_./-]{1,200}")||branch.contains("..")||branch.startsWith("/")||branch.endsWith("/")||branch.equals("."))
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"GitHub returned invalid branch metadata.");
        String language=bounded(metadata.path("language").asText("Not reported"),80);
        JsonNode tree=null;String status;String commit=null,treeRef=branch;
        if(archive){
            var ref=get(UriComponentsBuilder.fromUriString("https://api.github.com").pathSegment("repos",repo.owner,repo.name,"git","ref","heads",branch).build().encode().toUri());
            commit=ref.path("object").path("sha").asText("");
            if(!ref.path("ref").asText().equals("refs/heads/"+branch)||!"commit".equals(ref.path("object").path("type").asText())||!commit.matches("[a-f0-9]{40}"))throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Public commit metadata unavailable.");
            var resolved=get(UriComponentsBuilder.fromUriString("https://api.github.com").pathSegment("repos",repo.owner,repo.name,"git","commits",commit).build().encode().toUri());
            treeRef=resolved.path("tree").path("sha").asText("");
            if(!resolved.path("sha").asText().equals(commit)||!treeRef.matches("[a-f0-9]{40}"))throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Public commit tree unavailable.");
        }
        try{tree=get(treeUri(repo,treeRef));status="COMPLETE";if(archive&&!treeRef.equals(tree.path("sha").asText()))throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Public tree did not match the selected commit.");}
        catch(ResponseStatusException e){
            if(e.getStatusCode().value()==409)status="NO_TREE";
            else if(e.getStatusCode().value()==413)status="TOO_LARGE";
            else throw e;
        }
        Report base=report(repo,language,branch,tree,status);
        ManifestResult manifests=inspectManifests(repo,tree,base.treeStatus,deadline);
        Report result=withManifests(base,manifests);
        if(source){
            SourceResult sampled;
            boolean budgetBlocked="RATE_LIMITED".equals(manifests.status)||"BUDGET_UNAVAILABLE".equals(manifests.status);
            if(archive)sampled=inspectArchive(repo,commit,tree,base.treeStatus,deadline,budgetBlocked?manifests.status:null);
            else if(budgetBlocked)sampled=new SourceResult(manifests.status,null,0,0,List.of(),List.of());
            else sampled=inspectSources(repo,tree,base.treeStatus,deadline);
            result=withSources(result,sampled);
        }
        cache.put(key,result);if(cache.size()>MAX_CACHE)cache.remove(cache.keySet().iterator().next());
        return result;
    }
    /** Full-mode reservations are durable pending leases. Ambiguous/blocked
     * requests are never refunded; only definitive responses release pending. */
    private <T>T transport(java.util.function.Supplier<T> operation){
        authorizeInvite(activeInviteRequest);
        if(!fullInvite()){budget.reserve();return operation.get();}
        if(!budget.fullInviteConfigured())throw HostedProviderAccess.denied();
        String reservation=budget.reserveForRequest();
        boolean blocked=true;
        try{
            authorizeInvite(activeInviteRequest);T result=operation.get();blocked=false;return result;
        }catch(ResponseStatusException known){
            if(Set.of(404,409).contains(known.getStatusCode().value()))blocked=false;
            throw known;
        }finally{
            // Completion failure is itself fail-closed (durable pending/local fault).
            budget.completeRequest(reservation,blocked);
        }
    }
    private JsonNode get(URI uri){return get(uri,MAX_BODY);}
    private JsonNode get(URI uri,int maxBody){
        try {
            return transport(()->apiGet(uri).exchange((req,res)->{
                int status=res.getStatusCode().value();
                GitHubUpstreamDiagnostic.record("API",status,res.getHeaders());
                if(status==401){cooldown=Instant.now().plus(Duration.ofHours(1));throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"GitHub public-read authentication unavailable.");}
                if(status==429||status==403){cooldown=Instant.now().plus(Duration.ofHours(1));throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"GitHub restricted this public request. Try later.");}
                if(status==404)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Public repository or tree was not found. Private repositories are not supported.");
                if(status==409)throw new ResponseStatusException(HttpStatus.CONFLICT,"Repository tree unavailable or empty.");
                if(status!=200)throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"GitHub request failed or redirected. Check the exact repository URL.");
                byte[] bytes=res.getBody().readNBytes(maxBody+1);
                if(bytes.length>maxBody)throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,"Repository response exceeds the bounded review.");
                JsonNode result=mapper.readTree(bytes);
                if(result==null||!result.isObject())throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"GitHub response was not usable.");
                return result;
            }));
        }catch(ResponseStatusException e){throw e;}catch(RuntimeException e){throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"GitHub public metadata request failed; try later.");}
    }
    private ManifestResult inspectManifests(Repo repo,JsonNode tree,String treeStatus,long deadline){
        if(tree==null)return new ManifestResult("TREE_UNAVAILABLE",List.of(),List.of());
        List<Manifest> candidates=new ArrayList<>();
        boolean partial=!"COMPLETE".equals(treeStatus);
        int count=0;
        for(JsonNode row:tree.path("tree")){
            if(count++>=MAX_PATHS)break;
            String path=row.path("path").asText("");
            if(!PublicManifestInspector.allowed(path))continue;
            String sha=row.path("sha").asText("");
            long size=row.path("size").asLong(-1);
            if(!"blob".equals(row.path("type").asText())||!"100644".equals(row.path("mode").asText())
                  ||!sha.matches("[a-f0-9]{40}")||size<=0||size>PublicManifestInspector.MAX_BYTES){
                partial=true;continue;
            }
            candidates.add(new Manifest(path,sha,size));
        }
        candidates.sort(Comparator.comparingInt(c->PublicManifestInspector.PATHS.indexOf(c.path)));
        if(candidates.size()>MAX_MANIFESTS)partial=true;
        List<String> files=new ArrayList<>(),signals=new ArrayList<>();
        boolean limited=false,unavailable=false;
        for(Manifest candidate:candidates.stream().limit(MAX_MANIFESTS).toList()){
            if(System.nanoTime()>=deadline){partial=true;break;}
            byte[] content=null;
            try{
                JsonNode data=get(blobUri(repo,candidate.sha),MAX_BLOB_BODY);
                if(!candidate.sha.equals(data.path("sha").asText())||!"base64".equals(data.path("encoding").asText())||
                    candidate.size!=data.path("size").asLong(-1))throw new IllegalArgumentException("Blob metadata mismatch");
                String encoded=data.path("content").asText("").replace("\n","").replace("\r","");
                if(encoded.length()>((PublicManifestInspector.MAX_BYTES+2)/3)*4)throw new IllegalArgumentException("Manifest too large");
                content=Base64.getDecoder().decode(encoded);
                if(content.length!=candidate.size||content.length>PublicManifestInspector.MAX_BYTES||!gitBlobSha(content).equals(candidate.sha))
                    throw new IllegalArgumentException("Blob content mismatch");
                var inspection=PublicManifestInspector.inspectDetailed(candidate.path,content,mapper);
                signals.addAll(inspection.signals());
                files.add(candidate.path);
                if(!inspection.complete())partial=true;
            }catch(ResponseStatusException e){
                partial=true;
                // Keep the successful tree and any already parsed manifests; never fabricate absence.
                if(e.getStatusCode().value()==429){limited=true;break;}
                if(e.getStatusCode().value()==503){unavailable=true;break;}
            }catch(Exception e){partial=true; /* Never log untrusted manifest contents or parser errors. */}
            finally{if(content!=null)Arrays.fill(content,(byte)0);}
        }
        String status=limited?"RATE_LIMITED":unavailable?"BUDGET_UNAVAILABLE":partial?"PARTIAL":files.isEmpty()?"NO_SUPPORTED_MANIFEST":"CHECKED_SELECTED";
        return new ManifestResult(status,List.copyOf(files),List.copyOf(new LinkedHashSet<>(signals)));
    }
    private SourceResult inspectSources(Repo repo,JsonNode tree,String treeStatus,long deadline){
        if(tree==null)return new SourceResult("TREE_UNAVAILABLE",null,0,0,List.of(),List.of());
        List<SourceBlob> candidates=new ArrayList<>();Set<String> seenSha=new HashSet<>();
        boolean partial=!"COMPLETE".equals(treeStatus);
        int count=0;
        for(JsonNode row:tree.path("tree")){
            if(count++>=MAX_PATHS)break;
            var candidate=PublicSourceInspector.candidate(row.path("path").asText(""));
            if(candidate==null)continue;
            String sha=row.path("sha").asText("");long size=row.path("size").asLong(-1);
            if(!"blob".equals(row.path("type").asText())||!"100644".equals(row.path("mode").asText())||!sha.matches("[a-f0-9]{40}")||size<=0||size>PublicSourceInspector.MAX_BYTES){partial=true;continue;}
            if(seenSha.add(sha))candidates.add(new SourceBlob(candidate,sha,size));
        }
        candidates.sort(Comparator.comparingInt((SourceBlob c)->switch(c.candidate.kind()){
            case TEST -> 0;case WEB -> 1;case ML -> 2;case DATA -> 3;case UI -> 4;case SERVICE -> 5;case ENTRY -> 6;default -> 7;
        }).thenComparing(c->c.candidate.path()));
        List<SourceBlob> selected=new ArrayList<>();
        // Prioritize implementation + test, then distinct implementation kinds/languages.
        candidates.stream().filter(c->!c.candidate.test()).findFirst().ifPresent(selected::add);
        candidates.stream().filter(c->c.candidate.test()).findFirst().ifPresent(selected::add);
        Set<String> types=new HashSet<>();selected.forEach(c->types.add(c.candidate.language()+":"+c.candidate.kind()));
        for(SourceBlob c:candidates)if(selected.size()<MAX_SOURCE_FILES&&!selected.contains(c)&&types.add(c.candidate.language()+":"+c.candidate.kind()))selected.add(c);
        for(SourceBlob c:candidates)if(selected.size()<MAX_SOURCE_FILES&&!selected.contains(c))selected.add(c);
        int implementation=0,tests=0;boolean limited=false,unavailable=false;
        if(selected.size()<candidates.size())partial=true;
        LinkedHashSet<String> kinds=new LinkedHashSet<>(),indicators=new LinkedHashSet<>();
        for(SourceBlob c:selected){
            if(System.nanoTime()>=deadline){partial=true;break;}
            byte[] content=null;
            try{
                JsonNode data=get(blobUri(repo,c.sha),MAX_BLOB_BODY);
                if(!c.sha.equals(data.path("sha").asText())||!"base64".equals(data.path("encoding").asText())||c.size!=data.path("size").asLong(-1))
                    throw new IllegalArgumentException("Source blob metadata mismatch");
                String encoded=data.path("content").asText("").replace("\n","").replace("\r","");
                if(encoded.length()>((PublicSourceInspector.MAX_BYTES+2)/3)*4)throw new IllegalArgumentException("Source too large");
                content=Base64.getDecoder().decode(encoded);
                if(content.length!=c.size||content.length>PublicSourceInspector.MAX_BYTES||!gitBlobSha(content).equals(c.sha))throw new IllegalArgumentException("Source integrity mismatch");
                indicators.addAll(PublicSourceInspector.inspect(c.candidate,content));
                if(c.candidate.test())tests++;else implementation++;
                kinds.add(c.candidate.language()+" "+c.candidate.kind().name().toLowerCase(Locale.ROOT)+" sample");
            }catch(ResponseStatusException e){
                partial=true;if(e.getStatusCode().value()==429){limited=true;break;}if(e.getStatusCode().value()==503){unavailable=true;break;}
            }catch(Exception e){partial=true; /* No repository code, snippets, content or exception messages are logged. */}
            finally{if(content!=null)Arrays.fill(content,(byte)0);}
        }
        String status=limited?"RATE_LIMITED":unavailable?"BUDGET_UNAVAILABLE":partial?"PARTIAL":selected.isEmpty()?"NO_SUPPORTED_SOURCE":"CHECKED_SAMPLE";
        return new SourceResult(status,candidates.size(),implementation,tests,List.copyOf(kinds),List.copyOf(indicators));
    }
    private SourceResult inspectArchive(Repo repo,String commit,JsonNode tree,String status,long deadline,String preBlocked){
        Map<String,PublicArchiveInspector.Expected> expected=new LinkedHashMap<>();
        int candidates=0;
        if(tree==null||!"COMPLETE".equals(status))return new SourceResult("TREE_UNAVAILABLE",null,0,0,List.of(),List.of(),new ArchiveCoverage(commit,0,0,null));
        Set<String> allPaths=new HashSet<>();
        boolean archiveIncompatible=false;
        for(JsonNode row:tree.path("tree")){
            String path=row.path("path").asText(""),sha=row.path("sha").asText(""),type=row.path("type").asText(""),mode=row.path("mode").asText("");
            if(!row.path("path").isString()||path.isBlank()||path.length()>512||path.startsWith("/")||path.endsWith("/")||path.contains("//")||path.indexOf(0)>=0||Arrays.stream(path.split("/")).anyMatch(part->part.equals(".")||part.equals(".."))||!allPaths.add(path)||!sha.matches("[a-f0-9]{40}"))
                return new SourceResult("ARCHIVE_UNAVAILABLE",null,0,0,List.of(),List.of(),new ArchiveCoverage(commit,0,0,null));
            if("tree".equals(type)&&"040000".equals(mode)||"commit".equals(type)&&"160000".equals(mode))continue;
            // Symlinks are not regular files. Preserve the prior refusal to download
            // incompatible archives, while retaining a proven regular-file inventory.
            if("blob".equals(type)&&"120000".equals(mode)){archiveIncompatible=true;continue;}
            long size=row.path("size").asLong(-1);
            if(!"blob".equals(type)||!Set.of("100644","100755").contains(mode)||!row.path("size").isIntegralNumber()||!row.path("size").canConvertToLong()||size<0)
                return new SourceResult("ARCHIVE_UNAVAILABLE",null,0,0,List.of(),List.of(),new ArchiveCoverage(commit,0,0,null));
            var candidate=PublicSourceInspector.candidate(path);
            if(candidate!=null)candidates++;
            expected.put(path,new PublicArchiveInspector.Expected(sha,size,candidate));
        }
        ScopeCoverage unavailableScope=PublicArchiveInspector.unavailableCoverage(expected);
        if(archiveIncompatible||preBlocked!=null)
            return new SourceResult(preBlocked!=null?preBlocked:"ARCHIVE_UNAVAILABLE",candidates,0,0,List.of(),List.of(),new ArchiveCoverage(commit,0,0,candidates,PublicReadmeInspector.status("UNAVAILABLE"),unavailableScope));
        String readmePath=PublicReadmeInspector.rootPath(expected.keySet());
        var readme=readmePath==null?null:expected.get(readmePath);
        if(candidates==0&&(readme==null||readme.size()==0||readme.size()>PublicReadmeInspector.MAX_BYTES))
            return new SourceResult("NO_SUPPORTED_SOURCE",0,0,0,List.of(),List.of(),new ArchiveCoverage(commit,0,0,0,PublicReadmeInspector.status(readme==null?"NO_ROOT_README":readme.size()==0?"EMPTY":"TOO_LARGE"),unavailableScope));
        byte[] zip=null;
        try {
            if(System.nanoTime()>=deadline)throw new IllegalArgumentException();
            URI from=UriComponentsBuilder.fromUriString("https://api.github.com").pathSegment("repos",repo.owner,repo.name,"zipball",commit).build().encode().toUri();
            URI redirect=transport(()->apiGet(from).exchange((req,res)->{
                int code=res.getStatusCode().value();
                GitHubUpstreamDiagnostic.record("ARCHIVE_API",code,res.getHeaders());
                if(code==401){cooldown=Instant.now().plus(Duration.ofHours(1));throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"GitHub public-read authentication unavailable.");}
                if(code==403||code==429){cooldown=Instant.now().plus(Duration.ofHours(1));throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Public archive rate limited.");}
                if(code!=302)throw new IllegalArgumentException();
                URI location=res.getHeaders().getLocation();
                if(!safeArchiveRedirect(repo,commit,location))throw new IllegalArgumentException();
                return location;
            }));
            if(!safeArchiveRedirect(repo,commit,redirect))throw new IllegalArgumentException();
            zip=transport(()->client.get().uri(redirect).header("User-Agent","CareerOS-Public-Evidence").exchange((req,res)->{
                GitHubUpstreamDiagnostic.record("ARCHIVE_DOWNLOAD",res.getStatusCode().value(),res.getHeaders());
                if(res.getStatusCode().value()==429||res.getStatusCode().value()==403){cooldown=Instant.now().plus(Duration.ofHours(1));throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Public archive rate limited.");}
                if(res.getStatusCode().value()!=200||res.getHeaders().getContentLength()>PublicArchiveInspector.MAX_COMPRESSED)throw new IllegalArgumentException();
                var out=new java.io.ByteArrayOutputStream();byte[] buf=new byte[8192];
                for(int n;(n=res.getBody().read(buf))!=-1;){if(out.size()+n>PublicArchiveInspector.MAX_COMPRESSED||System.nanoTime()>=deadline)throw new IllegalArgumentException();out.write(buf,0,n);}
                return out.toByteArray();
            }));
            var inspected=PublicArchiveInspector.inspect(zip,expected,candidates,deadline);
            return new SourceResult(candidates==0?"NO_SUPPORTED_SOURCE":inspected.partial()?"ARCHIVE_PARTIAL":inspected.meaningfulImplementation()==0?"INSUFFICIENT_SOURCE":"CHECKED_ARCHIVE",candidates,inspected.implementation(),inspected.tests(),inspected.kinds(),inspected.indicators(),new ArchiveCoverage(commit,inspected.meaningfulImplementation(),inspected.meaningfulTests(),candidates,inspected.readme(),inspected.scopeCoverage()));
        }catch(ResponseStatusException ex){
            return new SourceResult(ex.getStatusCode().value()==429?"RATE_LIMITED":ex.getStatusCode().value()==503?"BUDGET_UNAVAILABLE":"ARCHIVE_UNAVAILABLE",candidates,0,0,List.of(),List.of(),new ArchiveCoverage(commit,0,0,candidates,PublicReadmeInspector.status("UNAVAILABLE"),unavailableScope));
        }catch(Exception ex){return new SourceResult("ARCHIVE_UNAVAILABLE",candidates,0,0,List.of(),List.of(),new ArchiveCoverage(commit,0,0,candidates,PublicReadmeInspector.status("UNAVAILABLE"),unavailableScope));}
        finally{if(zip!=null)Arrays.fill(zip,(byte)0);}
    }
    static boolean safeArchiveRedirect(Repo repo,String commit,URI url){
        if(url==null||!"https".equals(url.getScheme())||!"codeload.github.com".equals(url.getHost())||url.getPort()!=-1||url.getRawUserInfo()!=null||url.getRawQuery()!=null||url.getRawFragment()!=null)return false;
        String path=url.getRawPath();
        return path.equalsIgnoreCase("/"+repo.owner+"/"+repo.name+"/legacy.zip/"+commit)||path.equalsIgnoreCase("/"+repo.owner+"/"+repo.name+"/zip/"+commit);
    }
    private static Report withSources(Report p,SourceResult s){
        return new Report(p.repositoryUrl,p.repositoryName,p.primaryLanguage,p.defaultBranch,p.treeStatus,p.observedSignals,p.totalSignals,p.evidenceCoverage,p.inspectedEntries,p.stackSignals,p.assessments,p.strengths,p.improvementIdeas,p.resumeSuggestions,
            "Public metadata, filenames, recognized dependency declarations and bounded static patterns in explicitly reviewed public implementation/test files. Code is never executed; bounded README structure is optional. No raw README/source, private repo, live URL or snippets retained. These samples do not prove functionality, test execution, security, code quality, hiring or authorship.",s.archive!=null?"public-static-archive-v5":"public-static-sample-v4",p.fetchedAt,p.expiresAt,p.cacheHit,p.manifestStatus,p.manifestFiles,p.dependencySignals,p.fileIndicators,s.status,s.candidates,s.implementation,s.tests,s.kinds,s.indicators,s.archive);
    }
    static String gitBlobSha(byte[] bytes)throws Exception{
        MessageDigest digest=MessageDigest.getInstance("SHA-1");
        digest.update(("blob "+bytes.length+"\0").getBytes(StandardCharsets.US_ASCII));
        return HexFormat.of().formatHex(digest.digest(bytes));
    }
    private static Report withManifests(Report p,ManifestResult m){
        return new Report(p.repositoryUrl,p.repositoryName,p.primaryLanguage,p.defaultBranch,p.treeStatus,p.observedSignals,p.totalSignals,p.evidenceCoverage,p.inspectedEntries,p.stackSignals,p.assessments,p.strengths,p.improvementIdeas,p.resumeSuggestions,
            "Public repository filename signals and bounded recognized dependency declarations, when available. No source or README contents, private repositories, running app, demo URL, commit history, code execution or dependency resolution. File presence and declared dependencies do not prove working features, installed versions, authorship, test results, security, quality or hiring fit.","public-tree-manifest-v3",p.fetchedAt,p.expiresAt,false,m.status,m.files,m.signals,p.fileIndicators);
    }
    private static List<String> fileIndicators(List<String> paths){
        List<String> indicators=new ArrayList<>();
        // Static safe labels, not arbitrary filenames, path segments or contents.
        if(has(paths,p->file(p).matches("readme(?:\\..*)?")))indicators.add("README filename");
        if(has(paths,p->p.startsWith("docs/")))indicators.add("docs/ path");
        for(String name:List.of("pom.xml","package.json","requirements.txt","pyproject.toml","build.gradle","build.gradle.kts","dockerfile","docker-compose.yml","docker-compose.yaml","compose.yml","compose.yaml","vercel.json","render.yaml","security.md","dependabot.yml","dependabot.yaml","eslint.config.js","checkstyle.xml",".pre-commit-config.yaml",".pre-commit-config.yml","ruff.toml","prometheus.yml","prometheus.yaml","otel-collector.yml","otel-collector.yaml","application.properties","application.yml"))
            if(has(paths,p->named(p,name)))indicators.add(name.equals("dockerfile")?"Dockerfile":name);
        for(String prefix:List.of("src/main/java/","src/main/resources/","src/test/","src/","app/","frontend/","backend/","tests/",".github/workflows/"))
            if(has(paths,p->p.startsWith(prefix)))indicators.add(prefix+" path");
        if(has(paths,p->layer(p,"api","routes","controllers")))indicators.add("Reviewed API/route module path");
        if(has(paths,p->layer(p,"services","service")))indicators.add("Reviewed service module path");
        if(has(paths,p->layer(p,"models","schemas")||supportedImplementation(p)&&named(p,"models.py","model.py","schemas.py")))indicators.add("Reviewed model/schema module path");
        if(has(paths,PublicRepositoryEvidenceService::testPath))indicators.add("Test/spec filename or path");
        return List.copyOf(indicators);
    }
    private static Report withCache(Report p){return new Report(p.repositoryUrl,p.repositoryName,p.primaryLanguage,p.defaultBranch,p.treeStatus,p.observedSignals,p.totalSignals,p.evidenceCoverage,p.inspectedEntries,p.stackSignals,p.assessments,p.strengths,p.improvementIdeas,p.resumeSuggestions,p.review,p.version,p.fetchedAt,p.expiresAt,true,p.manifestStatus,p.manifestFiles,p.dependencySignals,p.fileIndicators,p.sourceStatus,p.sourceCandidates,p.sourceImplementationCount,p.sourceTestCount,p.sourceSampleKinds,p.sourceIndicators,p.archiveCoverage);}
    private static String bounded(String s,int n){return s.length()>n?s.substring(0,n):s;}
    private static boolean has(List<String> paths,Predicate<String> match){return paths.stream().anyMatch(match);}
    private static String file(String p){return p.substring(p.lastIndexOf('/')+1);}
    private static boolean named(String p,String...names){return Arrays.asList(names).contains(file(p));}
    private static boolean supportedImplementation(String path){
        var candidate=PublicSourceInspector.candidate(path);
        return candidate!=null&&!candidate.test();
    }
    private static boolean layer(String path,String...names){
        if(!supportedImplementation(path))return false;
        for(String part:path.split("/"))if(Arrays.asList(names).contains(part))return true;
        return false;
    }
    private static boolean structurePath(String path){
        return supportedImplementation(path)&&(path.startsWith("src/")||path.contains("/src/")||path.startsWith("app/")||
                layer(path,"api","routes","controllers","services","service","models","schemas")||
                path.contains("/")&&named(path,"models.py","views.py","urls.py","forms.py","schemas.py"));
    }
    private static boolean testPath(String path){
        var candidate=PublicSourceInspector.candidate(path);
        return candidate!=null&&candidate.test()||path.contains("/test/")||path.startsWith("tests/")||path.contains("/tests/")||
            file(path).matches("(?:test_.*|.*_test|test|tests)\\.py")||file(path).matches(".*(?:test|spec)\\.[a-z0-9]+");
    }
    private static Signal signal(List<String> p,boolean complete,String category,Predicate<String> match,String evidence,String action){
        boolean observed=has(p,match);
        // A missing recognized documentation filename is an explicit complete-tree
        // cue only. Other filename patterns cannot establish that tooling, tests,
        // deployment or architecture are absent; they may use another layout.
        boolean documentationGap=!observed&&complete&&"Documentation".equals(category);
        return new Signal(category,observed?"OBSERVED":documentationGap?"NOT_FOUND":"NOT_ASSESSED",
            observed?evidence:documentationGap?"No recognized README/docs filename in the complete inspected tree; other documentation may exist.":
            complete?"No recognized filename cue; alternative layouts or inline configuration were not assessed.":"Tree incomplete or unavailable; absence cannot be inferred.",action);
    }
    static Report report(Repo repo,String language,String branch,JsonNode tree,String status){
        List<String> paths=new ArrayList<>();
        int inspected=0;
        if(tree!=null){
            JsonNode list=tree.path("tree");
            if(!list.isArray()||!tree.path("truncated").isBoolean())throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"GitHub tree response was not usable.");
            status=tree.path("truncated").asBoolean()||list.size()>MAX_PATHS?"PARTIAL":"COMPLETE";
            for(JsonNode row:list){if(inspected>=MAX_PATHS)break;inspected++;
                String path=row.path("path").asText("");
                if(path.length()>512){status="PARTIAL";continue;}
                if(!row.path("type").asText().equals("blob")||row.path("mode").asText().equals("120000")||path.isBlank())continue;
                paths.add(path.toLowerCase(Locale.ROOT));
            }
        }
        boolean complete=status.equals("COMPLETE");
        List<Signal> checks=List.of(
            signal(paths,complete,"Architecture / structure",PublicRepositoryEvidenceService::structurePath,"Supported implementation/module path signal detected.","Explain module boundaries and data flow; inspect code yourself."),
            signal(paths,complete,"Code quality tooling",p->named(p,".eslintignore","eslint.config.js","eslint.config.mjs",".prettierrc","checkstyle.xml",".eslintrc.json",".pre-commit-config.yaml",".pre-commit-config.yml","ruff.toml",".ruff.toml",".flake8","pylintrc","mypy.ini","tox.ini"),"Lint/format/check configuration filename signal detected.","Run configured checks and review results; file presence does not prove quality."),
            signal(paths,complete,"Maintainability / dependencies",p->named(p,"package.json","pom.xml","build.gradle","requirements.txt","pyproject.toml","go.mod","cargo.toml"),"Dependency/build manifest filename detected.","Document dependency setup and version choices."),
            signal(paths,complete,"Documentation",p->file(p).matches("readme(?:\\..*)?")||p.startsWith("docs/"),"README or documentation-path filename detected.","Write setup, limitations and design instructions."),
            signal(paths,complete,"Testing",PublicRepositoryEvidenceService::testPath,"Test filename/directory signal detected.","Run tests and document coverage, failure cases and results."),
            signal(paths,complete,"Security practice",p->named(p,"security.md","dependabot.yml","dependabot.yaml"),"Security policy or dependency-update filename detected.","Review authorization, secrets handling and dependency findings independently."),
            signal(paths,complete,"Deployment",p->named(p,"dockerfile","docker-compose.yml","docker-compose.yaml","compose.yml","compose.yaml","vercel.json","render.yaml")||p.startsWith(".github/workflows/"),"Deployment or workflow filename detected.","Explain how you deploy and verify the running application.")
        );
        List<String> stack=new ArrayList<>();
        if(has(paths,p->named(p,"package.json")))stack.add("JavaScript ecosystem manifest");
        if(has(paths,p->named(p,"pom.xml","build.gradle","build.gradle.kts")))stack.add("JVM build manifest");
        if(has(paths,p->named(p,"requirements.txt","pyproject.toml","pipfile")))stack.add("Python manifest");
        if(has(paths,p->named(p,"dockerfile","docker-compose.yml","docker-compose.yaml","compose.yml","compose.yaml")))stack.add("Container configuration filename");
        if(has(paths,p->named(p,"go.mod")))stack.add("Go manifest");
        if(has(paths,p->named(p,"cargo.toml")))stack.add("Rust manifest");
        // These are explicit configuration filenames, never proof of installed
        // dependencies or a working framework. These remain filename-only observations.
        if(has(paths,p->named(p,"vite.config.js","vite.config.ts","vite.config.mjs")))stack.add("Vite configuration filename");
        if(has(paths,p->named(p,"next.config.js","next.config.mjs","next.config.ts")))stack.add("Next.js configuration filename");
        if(has(paths,p->named(p,"angular.json")))stack.add("Angular configuration filename");
        if(has(paths,p->named(p,"pubspec.yaml")))stack.add("Dart/Flutter ecosystem manifest filename");
        int seen=(int)checks.stream().filter(x->x.status.equals("OBSERVED")).count();
        List<Signal> all=new ArrayList<>(checks);
        all.add(new Signal("Scalability","NOT_ASSESSED","No performance or runtime tests executed.","Use reproducible load tests for a real performance claim."));
        all.add(new Signal("Complexity","NOT_ASSESSED","Static cues cannot establish design complexity or quality.","Explain design decisions and trade-offs; do not infer difficulty from tree size."));
        List<String> strengths=checks.stream().filter(x->x.status.equals("OBSERVED")).map(Signal::evidence).toList();
        List<String> ideas=checks.stream().filter(x->!x.status.equals("OBSERVED")).map(Signal::action).toList();
        Instant now=Instant.now();
        return new Report(repo.url(),repo.owner+"/"+repo.name,language,branch,status,seen,checks.size(),null,tree==null?null:inspected,List.copyOf(stack),List.copyOf(all),strengths,ideas,
            List.of("State the actual problem and your personal contribution.","Mention technologies you can explain; verify the inferred manifest signals yourself.","Include measured outcomes, tests or deployed demos only when you have evidence."),
            "File-name evidence only. No source, README content, secrets, commit history, private repos, running app or live URL was read. This is not an engineering quality score, security audit, hiring judgment, or estimate of work duration.","public-tree-evidence-v2",now,now.plus(TTL),false,"FILENAME_ONLY",List.of(),List.of(),fileIndicators(paths));
    }
}

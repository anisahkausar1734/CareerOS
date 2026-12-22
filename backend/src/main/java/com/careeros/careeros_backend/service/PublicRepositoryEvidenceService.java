package com.careeros.careeros_backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.*;
import java.util.function.Predicate;
import java.util.regex.Pattern;

@Service
public class PublicRepositoryEvidenceService {
    private static final int MAX_BODY=2*1024*1024, MAX_PATHS=5000, MAX_CACHE=50;
    private static final Duration TTL=Duration.ofMinutes(30);
    private static final Pattern URL=Pattern.compile("(?i)^https://github\\.com/([a-z0-9](?:[a-z0-9-]{0,38}))/([a-z0-9_.-]{1,100})/?$");
    private final GitHubEvidenceBudget budget;
    private final RestClient client;
    private final ObjectMapper mapper;
    private final Map<Repo,Report> cache=new LinkedHashMap<>(16,.75f,true);
    private Instant cooldown=Instant.EPOCH;
    @Autowired public PublicRepositoryEvidenceService(GitHubEvidenceBudget budget,ObjectMapper mapper){this(budget,mapper,httpClient());}
    PublicRepositoryEvidenceService(GitHubEvidenceBudget budget,ObjectMapper mapper,RestClient client){this.budget=budget;this.mapper=mapper;this.client=client;}
    private static RestClient httpClient(){
        var factory=new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build());
        factory.setReadTimeout(Duration.ofSeconds(15));
        return RestClient.builder().requestFactory(factory).build();
    }
    public record Request(String repositoryUrl,Boolean refresh){}
    record Repo(String owner,String name){String url(){return "https://github.com/"+owner+"/"+name;}}
    public record Signal(String category,String status,String evidence,String action){}
    public record Report(String repositoryUrl,String repositoryName,String primaryLanguage,String defaultBranch,
                         String treeStatus,Integer observedSignals,Integer totalSignals,Integer evidenceCoverage,
                         Integer inspectedEntries,List<String> stackSignals,List<Signal> assessments,
                         List<String> strengths,List<String> improvementIdeas,List<String> resumeSuggestions,
                         String review,String version,Instant fetchedAt,Instant expiresAt,boolean cacheHit){}
    static Repo normalize(String input){
        if(input==null||input.length()>160)throw bad();
        var m=URL.matcher(input.strip());
        if(!m.matches())throw bad();
        String owner=m.group(1).toLowerCase(Locale.ROOT),name=m.group(2).toLowerCase(Locale.ROOT);
        if(name.endsWith(".git"))name=name.substring(0,name.length()-4);
        if(name.isBlank()||name.equals(".")||name.equals(".."))throw bad();
        return new Repo(owner,name);
    }
    private static ResponseStatusException bad(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter only a public HTTPS GitHub repository URL: https://github.com/owner/repo");}
    private static URI metadataUri(Repo r){return UriComponentsBuilder.fromUriString("https://api.github.com").pathSegment("repos",r.owner,r.name).build().encode().toUri();}
    private static URI treeUri(Repo r,String branch){return UriComponentsBuilder.fromUriString("https://api.github.com").pathSegment("repos",r.owner,r.name,"git","trees",branch).queryParam("recursive","1").build().encode().toUri();}
    synchronized public Report analyze(Request request){
        Repo repo=normalize(request==null?null:request.repositoryUrl());
        cache.entrySet().removeIf(e->!e.getValue().expiresAt.isAfter(Instant.now()));
        Report existing=cache.get(repo);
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
        JsonNode tree=null;String status;
        try{tree=get(treeUri(repo,branch));status="COMPLETE";}
        catch(ResponseStatusException e){
            if(e.getStatusCode().value()==409)status="NO_TREE";
            else if(e.getStatusCode().value()==413)status="TOO_LARGE";
            else throw e;
        }
        Report result=report(repo,language,branch,tree,status);
        cache.put(repo,result);if(cache.size()>MAX_CACHE)cache.remove(cache.keySet().iterator().next());
        return result;
    }
    private JsonNode get(URI uri){
        budget.reserve();
        try {
            return client.get().uri(uri).header("Accept","application/vnd.github+json").header("User-Agent","CareerOS-Public-Evidence").header("X-GitHub-Api-Version","2022-11-28").exchange((req,res)->{
                int status=res.getStatusCode().value();
                if(status==429||status==403){cooldown=Instant.now().plus(Duration.ofHours(1));throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"GitHub restricted this public request. Try later.");}
                if(status==404)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Public repository or tree was not found. Private repositories are not supported.");
                if(status==409)throw new ResponseStatusException(HttpStatus.CONFLICT,"Repository tree unavailable or empty.");
                if(status!=200)throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"GitHub request failed or redirected. Check the exact repository URL.");
                byte[] bytes=res.getBody().readNBytes(MAX_BODY+1);
                if(bytes.length>MAX_BODY)throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,"Repository response exceeds the bounded review.");
                JsonNode result=mapper.readTree(bytes);
                if(result==null||!result.isObject())throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"GitHub response was not usable.");
                return result;
            });
        }catch(ResponseStatusException e){throw e;}catch(RuntimeException e){throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"GitHub public metadata request failed; try later.");}
    }
    private static Report withCache(Report p){return new Report(p.repositoryUrl,p.repositoryName,p.primaryLanguage,p.defaultBranch,p.treeStatus,p.observedSignals,p.totalSignals,p.evidenceCoverage,p.inspectedEntries,p.stackSignals,p.assessments,p.strengths,p.improvementIdeas,p.resumeSuggestions,p.review,p.version,p.fetchedAt,p.expiresAt,true);}
    private static String bounded(String s,int n){return s.length()>n?s.substring(0,n):s;}
    private static boolean has(List<String> paths,Predicate<String> match){return paths.stream().anyMatch(match);}
    private static String file(String p){return p.substring(p.lastIndexOf('/')+1);}
    private static boolean named(String p,String...names){return Arrays.asList(names).contains(file(p));}
    private static Signal signal(List<String> p,boolean complete,String category,Predicate<String> match,String evidence,String action){
        boolean observed=has(p,match);return new Signal(category,observed?"OBSERVED":complete?"NOT_FOUND":"NOT_ASSESSED",observed?evidence:complete?"No matching filename signal in inspected tree.":"Tree incomplete or unavailable; absence cannot be inferred.",action);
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
            signal(paths,complete,"Architecture / structure",p->p.contains("src/")||p.contains("app/"),"Source-directory filename signal detected.","Explain module boundaries and data flow; inspect code yourself."),
            signal(paths,complete,"Code quality tooling",p->named(p,".eslintignore","eslint.config.js","eslint.config.mjs",".prettierrc","checkstyle.xml",".eslintrc.json"),"Lint/format/config filename signal detected.","Run configured checks and review results; file presence does not prove quality."),
            signal(paths,complete,"Maintainability / dependencies",p->named(p,"package.json","pom.xml","build.gradle","requirements.txt","pyproject.toml","go.mod","cargo.toml"),"Dependency/build manifest filename detected.","Document dependency setup and version choices."),
            signal(paths,complete,"Documentation",p->file(p).matches("readme(?:\\..*)?")||p.startsWith("docs/"),"README or documentation-path filename detected.","Write setup, limitations and design instructions."),
            signal(paths,complete,"Testing",p->p.contains("/test/")||p.startsWith("tests/")||p.contains("/tests/")||file(p).matches(".*(?:test|spec)\\.[a-z0-9]+"),"Test filename/directory signal detected.","Run tests and document coverage, failure cases and results."),
            signal(paths,complete,"Security practice",p->named(p,"security.md","dependabot.yml","dependabot.yaml"),"Security policy or dependency-update filename detected.","Review authorization, secrets handling and dependency findings independently."),
            signal(paths,complete,"Deployment",p->named(p,"dockerfile","docker-compose.yml","compose.yml","vercel.json","render.yaml")||p.startsWith(".github/workflows/"),"Deployment or workflow filename detected.","Explain how you deploy and verify the running application.")
        );
        List<String> stack=new ArrayList<>();
        if(has(paths,p->named(p,"package.json")))stack.add("JavaScript ecosystem manifest");
        if(has(paths,p->named(p,"pom.xml","build.gradle","build.gradle.kts")))stack.add("JVM build manifest");
        if(has(paths,p->named(p,"requirements.txt","pyproject.toml","pipfile")))stack.add("Python manifest");
        if(has(paths,p->named(p,"dockerfile","docker-compose.yml","compose.yml")))stack.add("Container configuration filename");
        if(has(paths,p->named(p,"go.mod")))stack.add("Go manifest");
        if(has(paths,p->named(p,"cargo.toml")))stack.add("Rust manifest");
        int seen=(int)checks.stream().filter(x->x.status.equals("OBSERVED")).count();
        List<Signal> all=new ArrayList<>(checks);
        all.add(new Signal("Scalability","NOT_ASSESSED","No performance tests or runtime inspected.","Use reproducible load tests for a real performance claim."));
        all.add(new Signal("Complexity","NOT_ASSESSED","Source code and algorithms not inspected.","Explain design decisions and trade-offs; do not infer difficulty from tree size."));
        List<String> strengths=checks.stream().filter(x->x.status.equals("OBSERVED")).map(Signal::evidence).toList();
        List<String> ideas=checks.stream().filter(x->!x.status.equals("OBSERVED")).map(Signal::action).toList();
        Instant now=Instant.now();
        return new Report(repo.url(),repo.owner+"/"+repo.name,language,branch,status,seen,checks.size(),complete?(int)Math.round(100.0*seen/checks.size()):null,tree==null?null:inspected,List.copyOf(stack),List.copyOf(all),strengths,ideas,
            List.of("State the actual problem and your personal contribution.","Mention technologies you can explain; verify the inferred manifest signals yourself.","Include measured outcomes, tests or deployed demos only when you have evidence."),
            "File-name evidence only. No source, README content, secrets, commit history, private repos, running app or live URL was read. This is not an engineering quality score, security audit, hiring judgment, or estimate of work duration.","public-tree-evidence-v1",now,now.plus(TTL),false);
    }
}

package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.JobListing;
import com.careeros.careeros_backend.dto.JobSearchRequest;
import tools.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class JSearchJobProvider {
    private static final String ENDPOINT = "https://api.openwebninja.com/jsearch/search-v2";
    private static final Duration TTL = Duration.ofHours(12);
    private static final int MAX_CACHE_ENTRIES = 100;
    private static final Pattern GENERIC_TERM = Pattern.compile("[\\p{L}\\p{N} .,+#&()/-]{1,80}");

    private final JSearchBudget budget;
    private final RestClient client;
    private final String key;
    private final boolean enabled;
    private final boolean reviewProviderDescription;
    private HostedProviderAccess inviteAccess;
    @org.springframework.beans.factory.annotation.Autowired void configureInviteAccess(HostedProviderAccess access){inviteAccess=access;}
    private boolean fullInvite(){return inviteAccess!=null&&inviteAccess.invite();}
    private void requireInvite(){if(fullInvite())inviteAccess.require("jsearch");}
    private static final int MAX_FULL_RESPONSE=2*1024*1024;
    private static final tools.jackson.databind.json.JsonMapper FULL_MAPPER=tools.jackson.databind.json.JsonMapper.builder()
        .enable(tools.jackson.databind.DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
        .enable(tools.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    private final Map<Search, Cached> cache = new LinkedHashMap<>(16, .75f, true);

    public JSearchJobProvider(JSearchBudget budget){this(budget,"false");}
    @org.springframework.beans.factory.annotation.Autowired
    public JSearchJobProvider(JSearchBudget budget, @org.springframework.beans.factory.annotation.Value("${careeros.jsearch.review-provider-description:false}") String reviewDescription) {
        this(budget, httpClient(), System.getenv("JSEARCH_API_KEY"),
                "true".equalsIgnoreCase(System.getenv("JSEARCH_FREE_PLAN_CONFIRMED")),"true".equalsIgnoreCase(reviewDescription));
    }
    JSearchJobProvider(JSearchBudget budget, RestClient client, String key, boolean enabled) {this(budget,client,key,enabled,false);}
    JSearchJobProvider(JSearchBudget budget, RestClient client, String key, boolean enabled, boolean reviewProviderDescription) {
        this.budget = budget;
        this.client = client;
        this.key = key;
        this.enabled = enabled;
        this.reviewProviderDescription=reviewProviderDescription;
    }
    private static RestClient httpClient() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
            java.net.http.HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(java.net.http.HttpClient.Redirect.NEVER).build());
        factory.setReadTimeout(Duration.ofSeconds(60));
        return RestClient.builder().requestFactory(factory).build();
    }

    record Search(String role, String city, String workMode, String employment, String requirement) {}
    record Cached(Instant fetched, Instant expires, List<JobListing> jobs) {}
    public record SearchResult(List<JobListing> jobs, boolean cacheHit, Instant fetchedAt, Instant expiresAt) {}
    private Instant cooldownUntil = Instant.EPOCH;
    private boolean credentialsConfirmed(){return enabled&&key!=null&&!key.isBlank();}
    public boolean isConfigured() { return credentialsConfirmed()&&budget.configured()&&(!fullInvite()||inviteAccess.available("jsearch")&&budget.fullInviteConfigured()); }
    int dailyAttemptCap(){return budget.dailyCap();}
    int localCycleAttemptCap(){return budget.cycleCap();}

    // Serialize misses per instance to coalesce duplicate concurrent requests.
    // The persistent daily budget separately guards multiple instances.
    public List<JobListing> search(JobSearchRequest request, boolean internship) {
        return searchDetailed(request, internship).jobs();
    }
    public synchronized SearchResult searchDetailed(JobSearchRequest request, boolean internship) {
        requireInvite();
        if(fullInvite()){
            if(!budget.fullInviteConfigured())throw HostedProviderAccess.denied();
            if(request==null||request.getRole()==null||request.getRole().isBlank()||request.getCity()==null||request.getCity().isBlank())
                throw error(HttpStatus.BAD_REQUEST,"Choose an explicit listed generic role and location before searching.");
        }
        if (!credentialsConfirmed()) {
            throw error(HttpStatus.SERVICE_UNAVAILABLE,
                "Live search is not configured. An administrator must confirm the free hard-limit plan.");
        }
        if (request == null) throw error(HttpStatus.BAD_REQUEST, "A role is required.");
        Search search = normalize(request, internship);
        String company = term(request.getDreamCompany(), "");
        cache.entrySet().removeIf(e -> !e.getValue().expires().isAfter(Instant.now()));
        Cached cached = cache.get(search);
        boolean cacheHit = cached != null;
        if (cached == null) {
            if (Instant.now().isBefore(cooldownUntil))
                throw error(HttpStatus.TOO_MANY_REQUESTS, "Provider is quota-blocked. Cached searches may still work; verify the next billing-cycle reset.");
            JsonNode body;
            if(fullInvite()){
                String reservation=budget.reserveForRequest();
                boolean block=true;
                List<JobListing> parsed;
                try{
                    // Check again after the durable pending reservation.
                    requireInvite();
                    body=client.get().uri(uri(search)).header("x-api-key",key).exchange((req,res)->{
                        int upstream=res.getStatusCode().value();
                        if(upstream!=200)throw upstreamFailure(upstream);
                        if(res.getHeaders().getContentLength()>MAX_FULL_RESPONSE)throw error(HttpStatus.BAD_GATEWAY,"Live search response exceeded its bounded limit.");
                        byte[] bytes=res.getBody().readNBytes(MAX_FULL_RESPONSE+1);
                        if(bytes.length>MAX_FULL_RESPONSE)throw error(HttpStatus.BAD_GATEWAY,"Live search response exceeded its bounded limit.");
                        try{return FULL_MAPPER.readTree(bytes);}finally{Arrays.fill(bytes,(byte)0);}
                    });
                    // Never retain raw provider descriptions in full invite mode,
                    // even if an older deployment enabled local description review.
                    parsed=parse(body,search,false);
                    block=false;
                }catch(RestClientException unknown){
                    throw transportFailure(unknown);
                }catch(RuntimeException failed){
                    if(failed instanceof JSearchException safe)throw safe;
                    throw error(HttpStatus.BAD_GATEWAY,"Live search response could not be safely confirmed. No retry was attempted.");
                }finally{
                    // Ambiguous/failed response conservatively blocks the verified
                    // interval. Failure to acknowledge completion also stays closed.
                    if(block)cooldownUntil=Instant.MAX;
                    try{budget.completeRequest(reservation,block);}
                    catch(RuntimeException failed){cooldownUntil=Instant.MAX;throw failed;}
                }
                Instant fetched=Instant.now();cached=new Cached(fetched,fetched.plus(TTL),parsed);cache.put(search,cached);
                if(cache.size()>MAX_CACHE_ENTRIES)cache.remove(cache.keySet().iterator().next());
            }else{
            budget.reserve();
            try {
                body = client.get().uri(uri(search))
                    .header("x-api-key", key)
                    .retrieve().body(JsonNode.class);
            } catch (RestClientResponseException ex) {
                int upstream = ex.getStatusCode().value();
                if (upstream == 429) {
                    try{Instant end=budget.blockAfterProvider429();cooldownUntil=end==null?Instant.MAX:end;}catch(RuntimeException blocked){cooldownUntil=Instant.MAX;}
                }
                throw upstreamFailure(upstream);
            } catch (RestClientException ex) {
                throw transportFailure(ex);
            }
            Instant fetched = Instant.now();
            cached = new Cached(fetched, fetched.plus(TTL), parse(body, search,reviewProviderDescription));
            cache.put(search, cached);
            if (cache.size() > MAX_CACHE_ENTRIES) cache.remove(cache.keySet().iterator().next());
            }
        }
        requireInvite();
        List<JobListing> jobs = cached.jobs().stream()
            .filter(j -> company.isEmpty() || j.getCompany().toLowerCase(Locale.ROOT).contains(company))
            // DTOs are mutable; cache copies stay private.
            .map(JSearchJobProvider::copy).toList();
        return new SearchResult(jobs, cacheHit, cached.fetched(), cached.expires());
    }

    // Deliberately do not log or return exception messages, HTTP bodies, headers, request URIs or credentials.
    static JSearchException upstreamFailure(int status) {
        String prefix = "Live search provider HTTP " + status + ": ";
        return switch (status) {
            case 400, 422 -> error(HttpStatus.BAD_GATEWAY, prefix + "request parameters rejected. Do not retry unchanged.");
            case 401 -> error(HttpStatus.SERVICE_UNAVAILABLE, prefix + "credentials were rejected. Check your backend environment.");
            case 402, 403 -> error(HttpStatus.SERVICE_UNAVAILABLE, prefix + "free subscription or access needs attention. Do not purchase or upgrade.");
            case 404 -> error(HttpStatus.BAD_GATEWAY, prefix + "provider endpoint or source not found.");
            case 429 -> error(HttpStatus.TOO_MANY_REQUESTS, prefix + "free quota or rate limit exhausted. Check the provider dashboard.");
            case 504 -> error(HttpStatus.BAD_GATEWAY, prefix + "provider timed out. A request may still have counted; do not repeatedly retry.");
            default -> error(HttpStatus.BAD_GATEWAY, prefix + "request failed. Try later.");
        };
    }

    static JSearchException transportFailure(RestClientException ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof java.net.http.HttpTimeoutException || cause instanceof java.net.SocketTimeoutException)
                return error(HttpStatus.BAD_GATEWAY, "Live search timed out before a response. A request may still have counted; try later.");
            if (cause instanceof java.net.UnknownHostException)
                return error(HttpStatus.BAD_GATEWAY, "Live search DNS lookup failed before a response.");
            if (cause instanceof javax.net.ssl.SSLException)
                return error(HttpStatus.BAD_GATEWAY, "Live search secure connection failed before a response.");
            if (cause instanceof java.net.ConnectException)
                return error(HttpStatus.BAD_GATEWAY, "Live search connection failed before a response.");
        }
        return error(HttpStatus.BAD_GATEWAY, "Live search transport or response decoding failed. Try later.");
    }

    static Search normalize(JobSearchRequest r, boolean internship) {
        if(r==null)throw error(HttpStatus.BAD_REQUEST,"Choose valid search filters.");
        String role = OpportunityCatalog.role(r.getRole());
        String city = OpportunityCatalog.city(r.getCity());
        String mode = term(r.getWorkMode(), "");
        if (!Set.of("", "remote", "hybrid", "onsite").contains(mode))
            throw error(HttpStatus.BAD_REQUEST, "Unsupported work mode.");
        String type = r.getEmploymentType() == null ? "" :
            r.getEmploymentType().strip().toUpperCase(Locale.ROOT);
        if (!Set.of("", "PARTTIME", "FULLTIME", "INTERN", "CONTRACTOR").contains(type))
            throw error(HttpStatus.BAD_REQUEST, "Unsupported employment type.");
        if (internship) type = "INTERN";
        String exp = r.getExperience() == null ? "" : r.getExperience().strip();
        String req = switch (exp) {
            case "" -> "";
            case "Fresher" -> "no_experience";
            case "1-3 Years" -> "under_3_years_experience";
            case "3-5 Years", "5+ Years" -> "more_than_3_years_experience";
            default -> throw error(HttpStatus.BAD_REQUEST, "Unsupported experience filter.");
        };
        return new Search(role, city, mode, type, req);
    }

    private static String term(String value, String fallback) {
        if (value == null || value.isBlank()) return fallback;
        String clean = value.strip().replaceAll("\\s+", " ");
        if (!GENERIC_TERM.matcher(clean).matches() || clean.codePoints().noneMatch(Character::isLetter) || clean.contains(".."))
            throw error(HttpStatus.BAD_REQUEST, "Use only generic role, city or employer keywords; no contact details or IDs.");
        return clean.toLowerCase(Locale.ROOT);
    }

    static URI uri(Search s) {
        // Provider rejected the richer request (HTTP 400) while minimal search-v2 worked.
        // Send a plain role query and documented filters only; no optional field projection.
        String query = "ai/ml engineer".equals(s.role()) ? "ai machine learning engineer" : s.role();
        if ("INTERN".equals(s.employment()) && !query.matches(".*\\bintern(ship)?\\b.*")) query += " internship";
        else if ("PARTTIME".equals(s.employment())) query += " part time";
        if ("hybrid".equals(s.workMode())) query += " hybrid";
        if ("onsite".equals(s.workMode())) query += " onsite";
        query += " in " + s.city();
        var builder = UriComponentsBuilder.fromUriString(ENDPOINT)
            .queryParam("query", "{query}").queryParam("country", "in")
            .queryParam("num_pages", 1).queryParam("date_posted", "month");
        if ("remote".equals(s.workMode())) builder.queryParam("work_from_home", true);
        if (!s.employment().isEmpty()) builder.queryParam("employment_types", s.employment());
        if (!s.requirement().isEmpty()) builder.queryParam("job_requirements", s.requirement());
        return builder.encode().buildAndExpand(Map.of("query", query)).toUri();
    }

    static List<JobListing> parse(JsonNode response, Search s) {return parse(response,s,false);}
    static List<JobListing> parse(JsonNode response, Search s, boolean reviewProviderDescription) {
        if (response == null || !"OK".equals(response.path("status").asText()) ||
                !response.path("data").path("jobs").isArray())
            throw error(HttpStatus.BAD_GATEWAY, "Live search provider returned an unexpected response.");
        Map<String, JobListing> result = new LinkedHashMap<>();
        for (JsonNode j : response.path("data").path("jobs")) {
            String id = field(j, "job_uid", 256);
            if (id.isEmpty()) id = field(j, "job_id", 512);
            String title = field(j, "job_title", 180);
            String link = safeLink(j.path("job_apply_link").asText(""));
            String country = field(j, "job_country", 20);
            if (id.isEmpty() || title.isEmpty() || link.isEmpty() ||
                !Set.of("IN","INDIA").contains(country.toUpperCase(Locale.ROOT))) continue;
            Set<String> types = new HashSet<>();
            j.path("job_employment_types").forEach(n -> types.add(n.asText("")));
            if (!s.employment().isEmpty() && !types.contains(s.employment())) continue;
            Boolean remote = j.path("job_is_remote").isBoolean() ? j.path("job_is_remote").asBoolean() : null;
            String arrangement = field(j, "work_arrangement", 50).toLowerCase(Locale.ROOT);
            if ("remote".equals(s.workMode()) && !Boolean.TRUE.equals(remote) && !"remote".equals(arrangement)) continue;
            if ("hybrid".equals(s.workMode()) && !"hybrid".equals(arrangement)) continue;
            if ("onsite".equals(s.workMode()) && !Set.of("onsite", "on-site", "on_site").contains(arrangement)) continue;
            String company = field(j, "employer_name", 180);
            String location = field(j, "job_location", 180);
            String city = field(j, "job_city", 180);
            if (!s.city().equals("india") && !OpportunityCatalog.matchesCity(s.city(), city, location)) continue;
            String publisher = field(j, "job_publisher", 120);
            String employment = field(j, "job_employment_type", 60);
            String posted = field(j, "job_posted_at_datetime_utc", 40);
            String listingId = "jsearch:" + id;
            PlainDescription provider=reviewProviderDescription?plainDescription(j.path("job_description")):null;
            result.putIfAbsent(listingId, JobListing.builder()
                    .id(listingId).source("JSearch (OpenWeb Ninja)")
                    .publisher(publisher.isEmpty() ? "Original listing" : publisher)
                    .title(title).company(company.isEmpty() ? "Not specified" : company)
                    .location(location.isEmpty() ? "Not specified" : location)
                    .employmentType(employment).postedAt(posted).remote(remote).applyLink(link)
                    .description("See the original listing for requirements and eligibility.")
                    .providerDescription(provider==null?null:provider.text()).providerDescriptionTruncated(provider==null?null:provider.truncated()).build());
            if (result.size() >= 10) break;
        }
        return List.copyOf(result.values());
    }

    private record PlainDescription(String text,boolean truncated){}
    private static PlainDescription plainDescription(JsonNode node){
        if(!node.isTextual())return null;
        String raw=node.asText("");
        // Bound inspection to one small prefix, never interpret markup. Keep
        // plain text (UI must render as text), line breaks and ordinary words.
        int end=Math.min(5000,raw.length());
        if(end<raw.length()&&end>0&&Character.isHighSurrogate(raw.charAt(end-1)))end--;
        StringBuilder safe=new StringBuilder();
        String prefix=raw.substring(0,end).replaceAll("(?s)<[^>]{0,200}>"," ");
        for(int cp:prefix.codePoints().toArray()){
            if(Character.isISOControl(cp)&&cp!='\n'&&cp!='\r'&&cp!='\t'||Character.getType(cp)==Character.FORMAT||(cp>=0xD800&&cp<=0xDFFF))continue;
            safe.appendCodePoint(cp=='<'||cp=='>'?' ':cp);
        }
        String text=safe.toString().strip();
        return text.isBlank()?null:new PlainDescription(text,end<raw.length());
    }
    private static String field(JsonNode j, String name, int limit) {
        String text = j.path(name).asText("").replaceAll("[\\p{Cntrl}]", " ").strip();
        return text.substring(0, Math.min(limit, text.length()));
    }
    private static String safeLink(String url) {
        try {
            URI uri = URI.create(url);
            if (url.length() > 3500 || !"https".equalsIgnoreCase(uri.getScheme()) ||
                    uri.getHost() == null || uri.getUserInfo() != null) return "";
            String host=uri.getHost().toLowerCase(Locale.ROOT);
            if (!host.contains(".") || host.endsWith(".local") || host.endsWith(".localhost") ||
                host.endsWith(".internal") || host.matches("[0-9.]+") || host.contains(":")) return "";
            return url;
        } catch (IllegalArgumentException ex) { return ""; }
    }

    private static JobListing copy(JobListing j) {
        return JobListing.builder().id(j.getId()).source(j.getSource()).publisher(j.getPublisher())
            .employmentType(j.getEmploymentType()).postedAt(j.getPostedAt()).remote(j.getRemote())
            .title(j.getTitle()).company(j.getCompany()).location(j.getLocation())
            .applyLink(j.getApplyLink()).description(j.getDescription()).providerDescription(j.getProviderDescription()).providerDescriptionTruncated(j.getProviderDescriptionTruncated()).build();
    }

    private static JSearchException error(HttpStatus status, String message) {
        return new JSearchException(status, message);
    }
}

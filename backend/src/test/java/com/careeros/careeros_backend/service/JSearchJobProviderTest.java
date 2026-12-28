package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.JobSearchRequest;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static org.hamcrest.Matchers.containsString;

class JSearchJobProviderTest {
    private static final String RESPONSE = """
      {"status":"OK","data":{"jobs":[
      {"job_id":"one","job_title":"Java Intern","employer_name":"Sample Company","job_publisher":"Sample Careers",
       "job_employment_type":"Internship","job_employment_types":["INTERN"],"job_apply_link":"https://example.com/apply",
       "job_country":"IN","job_location":"Hyderabad","job_is_remote":true,"job_description":"do not retain this"},
      {"job_id":"one","job_title":"Java Intern","job_employment_types":["INTERN"],"job_apply_link":"https://example.com/apply","job_country":"IN","job_is_remote":true},
      {"job_id":"two","job_title":"Java Engineer","job_employment_types":["FULLTIME"],"job_apply_link":"https://example.com/full","job_country":"IN","job_is_remote":true},
      {"job_id":"three","job_title":"Java Intern","job_employment_types":["INTERN"],"job_apply_link":"javascript:alert(1)","job_country":"IN","job_is_remote":true},
      {"job_id":"four","job_title":"Java Intern","job_employment_types":["INTERN"],"job_apply_link":"https://example.com/us","job_country":"US","job_is_remote":true},
      {"job_id":"five","job_title":"Java Intern","job_employment_types":["INTERN"],"job_apply_link":"https://example.com/onsite","job_country":"IN","job_is_remote":false}
      ]}}
      """;
    @Test void filtersParsesDeduplicatesAndCachesWithoutCopyingDescriptions() {
        var budget = mock(JSearchBudget.class);
        var builder = RestClient.builder();
        var mockServer = MockRestServiceServer.bindTo(builder).build();
        mockServer.expect(requestTo(containsString("country=in")))
            .andExpect(requestTo(containsString("num_pages=1")))
            .andExpect(requestTo(containsString("employment_types=INTERN")))
            .andExpect(requestTo(containsString("work_from_home=true")))
            .andExpect(header("x-api-key", "test-key"))
            .andRespond(withSuccess(RESPONSE, MediaType.APPLICATION_JSON));
        var provider = new JSearchJobProvider(budget, builder.build(), "test-key", true);
        var request = new JobSearchRequest();
        request.setRole("Java Intern"); request.setCity("Hyderabad"); request.setWorkMode("Remote");
        var list = provider.search(request, true);
        assertEquals(1, list.size());
        assertEquals("jsearch:one", list.get(0).getId());
        assertEquals("Sample Careers", list.get(0).getPublisher());
        assertFalse(list.get(0).getDescription().contains("do not retain"));
        assertNull(list.get(0).getProviderDescription());assertNull(list.get(0).getProviderDescriptionTruncated());
        list.get(0).setCompany("mutated");
        request.setDreamCompany("Sample");
        assertEquals("Sample Company", provider.search(request, true).get(0).getCompany());
        request.setDreamCompany("Other");
        assertTrue(provider.search(request, true).isEmpty());
        verify(budget, times(1)).reserve(); mockServer.verify();
    }
    @Test void disabledOrInvalidInputNeverConsumesBudget() {
        var budget = mock(JSearchBudget.class);
        var provider = new JSearchJobProvider(budget, RestClient.create(), "test-key", false);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, assertThrows(JSearchException.class,
            () -> provider.search(new JobSearchRequest(), false)).getStatus());
        var enabled = new JSearchJobProvider(budget, RestClient.create(), "test-key", true);
        var request = new JobSearchRequest(); request.setRole("student@example.com");
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(JSearchException.class,
            () -> enabled.search(request, false)).getStatus());
        verifyNoInteractions(budget);
    }
    @Test void budgetFailureStopsBeforeHttpAndProvider429IsExplicit() {
        var builder = RestClient.builder();
        var mockServer = MockRestServiceServer.bindTo(builder).build();
        var budget = mock(JSearchBudget.class);
        doThrow(new JSearchException(HttpStatus.TOO_MANY_REQUESTS, "daily cap")).when(budget).reserve();
        var blocked = new JSearchJobProvider(budget, builder.build(), "test-key", true);
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, assertThrows(JSearchException.class,
            () -> blocked.search(new JobSearchRequest(), false)).getStatus());
        mockServer.verify();
        var b2 = RestClient.builder(); var server2 = MockRestServiceServer.bindTo(b2).build();
        server2.expect(requestTo(containsString("country=in"))).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        var provider = new JSearchJobProvider(mock(JSearchBudget.class), b2.build(), "test-key", true);
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, assertThrows(JSearchException.class,
            () -> provider.search(new JobSearchRequest(), false)).getStatus());
        server2.verify();
    }
    @Test void provider429BlocksFurtherMissesWithoutRetryAndUsesDurableBlock(){
        var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();var budget=mock(JSearchBudget.class);
        when(budget.blockAfterProvider429()).thenReturn(java.time.Instant.now().plus(java.time.Duration.ofDays(1)));
        server.expect(requestTo(containsString("country=in"))).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        var provider=new JSearchJobProvider(budget,builder.build(),"fixture-key",true);
        assertEquals(HttpStatus.TOO_MANY_REQUESTS,assertThrows(JSearchException.class,()->provider.search(new JobSearchRequest(),false)).getStatus());
        assertEquals(HttpStatus.TOO_MANY_REQUESTS,assertThrows(JSearchException.class,()->provider.search(new JobSearchRequest(),false)).getStatus());
        verify(budget,times(1)).reserve();verify(budget,times(1)).blockAfterProvider429();server.verify();
    }
    @Test void providerDescriptionExplicitOptInIsBoundedPlainTransientAndCacheCopied(){
        var budget=mock(JSearchBudget.class);var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
        String longDescription="<b>Python</b> "+"x".repeat(5100);
        String payload=RESPONSE.replace("do not retain this",longDescription);
        server.expect(requestTo(containsString("country=in"))).andRespond(withSuccess(payload,MediaType.APPLICATION_JSON));
        var provider=new JSearchJobProvider(budget,builder.build(),"fixture-key",true,true);
        var req=new JobSearchRequest();req.setRole("Java Intern");req.setCity("Hyderabad");req.setWorkMode("Remote");
        var list=provider.search(req,true);assertEquals(1,list.size());var item=list.get(0);
        assertTrue(item.getProviderDescription().contains("Python"));assertTrue(item.getProviderDescription().length()<=5000);
        assertFalse(item.getProviderDescription().contains("<"));assertTrue(item.getProviderDescriptionTruncated());
        assertFalse(item.getDescription().contains("Python"));
        item.setProviderDescription("mutated");
        var cached=provider.search(req,true).get(0);assertFalse(cached.getProviderDescription().contains("mutated"));
        var ranked=LocalOpportunityService.rank(java.util.List.of(cached),null).get(0);
        assertEquals(cached.getProviderDescription(),ranked.getProviderDescription());assertTrue(ranked.getProviderDescriptionTruncated());
        verify(budget,times(1)).reserve();server.verify();
    }
    @Test void parttimeQueryAndMalformedPayload() {
        var request = new JobSearchRequest(); request.setRole("C++ Developer"); request.setEmploymentType("PARTTIME");
        var s = JSearchJobProvider.normalize(request, false);
        String uri = JSearchJobProvider.uri(s).toString();
        assertTrue(uri.contains("employment_types=PARTTIME"));
        assertTrue(uri.contains("c%2B%2B"));
        assertEquals(HttpStatus.BAD_GATEWAY, assertThrows(JSearchException.class,
            () -> JSearchJobProvider.parse(null, s)).getStatus());
    }

    @Test void detailedCacheMetadataAndCityCountryRules() {
        var budget=mock(JSearchBudget.class);
        var builder=RestClient.builder(); var server=MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(containsString("country=in"))).andRespond(withSuccess(RESPONSE, MediaType.APPLICATION_JSON));
        var provider=new JSearchJobProvider(budget,builder.build(),"test-key",true);
        var request=new JobSearchRequest(); request.setRole("Java Intern"); request.setCity("Hyderabad");request.setWorkMode("Remote");
        var first=provider.searchDetailed(request,true);var second=provider.searchDetailed(request,true);
        assertFalse(first.cacheHit());assertTrue(second.cacheHit());assertEquals(first.fetchedAt(),second.fetchedAt());
        assertEquals(43200,java.time.Duration.between(first.fetchedAt(),first.expiresAt()).getSeconds());
        assertEquals(1,second.jobs().size());verify(budget,times(1)).reserve();server.verify();
        var wrongCity=new JobSearchRequest(); wrongCity.setRole("Java Intern");wrongCity.setCity("Visakhapatnam");
        try { assertTrue(JSearchJobProvider.parse(new tools.jackson.databind.ObjectMapper().readTree(RESPONSE),JSearchJobProvider.normalize(wrongCity,true)).isEmpty()); }
        catch (tools.jackson.core.JacksonException ex){fail(ex);}
    }

    @Test void statusDiagnosticsNeverEchoUpstreamBodyOrCredentialsAndNeverRetry() {
        for (int code : new int[]{400,401,402,403,404,422,429,500,503,504}) {
            var builder=RestClient.builder();
            var server=MockRestServiceServer.bindTo(builder).build();
            var budget=mock(JSearchBudget.class);
            server.expect(requestTo(containsString("country=in")))
                .andRespond(withStatus(HttpStatus.valueOf(code)).body("synthetic-private-body test-key"));
            var provider=new JSearchJobProvider(budget,builder.build(),"test-key",true);
            var ex=assertThrows(JSearchException.class,()->provider.search(new JobSearchRequest(),false));
            assertTrue(ex.getMessage().contains("HTTP "+code));
            assertFalse(ex.getMessage().contains("synthetic-private-body"));
            assertFalse(ex.getMessage().contains("test-key"));
            verify(budget,times(1)).reserve();
            server.verify();
        }
    }
    @Test void transportDiagnosticsDoNotExposeExceptionMessages() {
        var ex=new org.springframework.web.client.ResourceAccessException("synthetic private header",new java.net.SocketTimeoutException("synthetic key"));
        String message=JSearchJobProvider.transportFailure(ex).getMessage();
        assertTrue(message.contains("timed out"));
        assertFalse(message.contains("synthetic"));
    }

    @Test void curatedEngineeringRoleUsesGenericInternshipQueryOnly(){
        var request=new JobSearchRequest();request.setRole("Mechanical Engineer");request.setCity("Visakhapatnam");
        var uri=JSearchJobProvider.uri(JSearchJobProvider.normalize(request,true)).toString();
        assertTrue(uri.contains("mechanical%20engineer%20internship%20in%20visakhapatnam"));assertTrue(uri.contains("num_pages=1"));
        request.setRole("Mechanical Engineer private candidate name");
        assertThrows(JSearchException.class,()->JSearchJobProvider.normalize(request,true));
    }
    @Test void exactIndiaAiInternshipRequestUsesDocumentedFiltersWithoutFieldProjection() {
        var builder=RestClient.builder();
        var server=MockRestServiceServer.bindTo(builder).build();
        var budget=mock(JSearchBudget.class);
        String expected="https://api.openwebninja.com/jsearch/search-v2?query=ai%20machine%20learning%20engineer%20internship%20in%20india&country=in&num_pages=1&date_posted=month&work_from_home=true&employment_types=INTERN&job_requirements=no_experience";
        server.expect(requestTo(expected))
            .andExpect(header("x-api-key","test-key"))
            .andRespond(withSuccess(RESPONSE,MediaType.APPLICATION_JSON));
        var provider=new JSearchJobProvider(budget,builder.build(),"test-key",true);
        var request=new JobSearchRequest();
        request.setRole("AI/ML Engineer");request.setCity("India");request.setWorkMode("Remote");request.setExperience("Fresher");
        var first=provider.searchDetailed(request,true);
        assertEquals(1,first.jobs().size());
        assertEquals("jsearch:one",first.jobs().get(0).getId());
        assertFalse(first.jobs().get(0).getDescription().contains("do not retain"));
        assertFalse(first.cacheHit());
        assertTrue(provider.searchDetailed(request,true).cacheHit());
        verify(budget,times(1)).reserve();
        server.verify();
    }
}

package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.config.HostedBetaPolicyTest;
import com.careeros.careeros_backend.config.HostedProviderAccessPolicyFixture;
import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.dto.JobSearchRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static org.hamcrest.Matchers.containsString;

class HostedProviderAccessTest {
    static final String EMAIL=HostedBetaPolicyTest.EMAIL;
    static final String ID="fixture-own-account";
    static final String REPO="https://github.com/fakeowner/fakerepo";
    private User user;
    private MockHttpServletRequest req;
    @BeforeEach void owner(){
        user=User.builder().email(EMAIL).id(ID).isActive(true).isEmailVerified(true).authVersion(1L).ownershipSchema(1).deletionPending(false).role("STUDENT").betaPrivacyVersion("full-v1").betaConsentAt(HostedProviderAccessPolicyFixture.NOW.minusSeconds(1)).betaAdultAcceptedAt(HostedProviderAccessPolicyFixture.NOW.minusSeconds(1)).build();
        OwnerTestContext.bind(user);req=(MockHttpServletRequest)((ServletRequestAttributes)RequestContextHolder.getRequestAttributes()).getRequest();
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(EMAIL,null,List.of()));
    }
    @AfterEach void clear(){OwnerTestContext.clear();SecurityContextHolder.clearContext();}
    private HostedProviderAccess access(String provider,UserRepository users){
        when(users.findById(ID)).thenReturn(Optional.of(user));return new HostedProviderAccess(HostedProviderAccessPolicyFixture.enabled(provider),users);
    }
    @Test void explicitSingleConsentOwnerAndCurrentVerifiedAccountAreAllRequired(){
        var users=mock(UserRepository.class);var gate=access("github",users);
        assertThrows(ResponseStatusException.class,()->gate.require("github"));
        verify(users,never()).findById(anyString());
        req.addHeader(HostedProviderAccess.CONSENT,"github");
        assertDoesNotThrow(()->gate.require("github"));
        assertThrows(ResponseStatusException.class,()->gate.require("jsearch"));
        user.setIsActive(false);assertThrows(ResponseStatusException.class,()->gate.require("github"));
        user.setIsActive(true);req.addHeader(HostedProviderAccess.CONSENT,"github");
        assertThrows(ResponseStatusException.class,()->gate.require("github"));
    }
    @Test void githubOwnSavedRepositoryAndConsentBeforeAnyReservationAndDurable403Block(){
        var users=mock(UserRepository.class);var gate=access("github",users);var budget=mock(GitHubEvidenceBudget.class);var portfolio=mock(LocalPortfolioService.class);
        var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
        var svc=new PublicRepositoryEvidenceService(budget,new ObjectMapper(),builder.build());svc.configureInviteAccess(gate,portfolio);
        var request=new PublicRepositoryEvidenceService.Request(REPO,false,"owned-project",true,true);
        assertThrows(ResponseStatusException.class,()->svc.analyze(request));verifyNoInteractions(budget,portfolio);
        req.addHeader(HostedProviderAccess.CONSENT,"github");
        assertThrows(ResponseStatusException.class,()->svc.analyze(new PublicRepositoryEvidenceService.Request(REPO,false)));verifyNoInteractions(budget,portfolio);
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND)).when(portfolio).authorizePublicReview(EMAIL,"owned-project",REPO);
        assertThrows(ResponseStatusException.class,()->svc.analyze(request));verifyNoInteractions(budget);
        doNothing().when(portfolio).authorizePublicReview(EMAIL,"owned-project",REPO);
        when(budget.fullInviteConfigured()).thenReturn(true);when(budget.reserveForRequest()).thenReturn("fixture-reservation");
        server.expect(requestTo(REPO.replace("github.com/","api.github.com/repos/"))).andExpect(headerDoesNotExist("Authorization")).andRespond(withStatus(HttpStatus.FORBIDDEN));
        assertEquals(429,assertThrows(ResponseStatusException.class,()->svc.analyze(request)).getStatusCode().value());
        verify(budget).reserveForRequest();verify(budget).completeRequest("fixture-reservation",true);verify(budget,never()).reserve();server.verify();
    }
    private static JobSearchRequest query(){var r=new JobSearchRequest();r.setRole("Java Intern");r.setCity("India");r.setDreamCompany("Private Company Filter");return r;}
    @Test void jsearchOnlyCuratedExplicitQueryNoRawDescriptionAndOwnerConsentBeforeCacheOrNetwork(){
        var users=mock(UserRepository.class);var gate=access("jsearch",users);var budget=mock(JSearchBudget.class);
        when(budget.fullInviteConfigured()).thenReturn(true);when(budget.reserveForRequest()).thenReturn("fixture-reservation");var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
        var svc=new JSearchJobProvider(budget,builder.build(),"fixture-key",true,true);svc.configureInviteAccess(gate);
        assertThrows(ResponseStatusException.class,()->svc.search(query(),true));verifyNoInteractions(budget);
        req.addHeader(HostedProviderAccess.CONSENT,"jsearch");
        assertThrows(JSearchException.class,()->svc.search(new JobSearchRequest(),true));verify(budget,never()).reserveForRequest();
        var invalid=query();invalid.setRole("student@fixture-college.edu");assertThrows(JSearchException.class,()->svc.search(invalid,true));verify(budget,never()).reserveForRequest();
        String result="""
          {"status":"OK","data":{"jobs":[{"job_id":"fixture","job_title":"Java Intern","employer_name":"Private Company Filter","job_employment_types":["INTERN"],"job_apply_link":"https://example.com/apply","job_country":"IN","job_location":"India","job_is_remote":false,"job_description":"Never retain this raw provider text."}]}}
          """;
        server.expect(requestTo(containsString("country=in"))).andExpect(r->{
            String url=r.getURI().toString();assertFalse(url.contains("Private"));assertFalse(url.contains("fixture-college"));assertFalse(url.contains("student"));
        }).andRespond(withSuccess(result,MediaType.APPLICATION_JSON));
        var rows=svc.search(query(),true);assertEquals(1,rows.size());assertNull(rows.get(0).getProviderDescription());assertNull(rows.get(0).getProviderDescriptionTruncated());
        assertFalse(rows.get(0).getDescription().contains("Never retain"));assertEquals(1,svc.search(query(),true).size());
        user.setIsActive(false);assertThrows(ResponseStatusException.class,()->svc.search(query(),true));
        verify(budget).reserveForRequest();verify(budget).completeRequest("fixture-reservation",false);verify(budget,never()).reserve();server.verify();
    }
    @Test void fullJsearchForbiddenOrUnknownResponseBlocksDurablyWithoutRetry(){
        var users=mock(UserRepository.class);var gate=access("jsearch",users);
        req.addHeader(HostedProviderAccess.CONSENT,"jsearch");
        for(boolean invalidBody:new boolean[]{false,true}){
            var budget=mock(JSearchBudget.class);when(budget.fullInviteConfigured()).thenReturn(true);when(budget.reserveForRequest()).thenReturn("fixture-reservation");var builder=RestClient.builder();var server=MockRestServiceServer.bindTo(builder).build();
            var svc=new JSearchJobProvider(budget,builder.build(),"fixture-key",true);svc.configureInviteAccess(gate);
            server.expect(requestTo(containsString("country=in"))).andRespond(invalidBody?withSuccess("{broken",MediaType.APPLICATION_JSON):withStatus(HttpStatus.FORBIDDEN));
            assertThrows(JSearchException.class,()->svc.search(query(),true));assertThrows(JSearchException.class,()->svc.search(query(),true));
            verify(budget).reserveForRequest();verify(budget).completeRequest("fixture-reservation",true);verify(budget,never()).reserve();verify(budget,never()).blockAfterProvider429();server.verify();
        }
    }
}

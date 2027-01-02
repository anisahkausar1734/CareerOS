package com.careeros.careeros_backend.config;

import com.careeros.careeros_backend.dto.StudentProfileRequest;
import com.careeros.careeros_backend.dto.ApplicationRequest;
import com.careeros.careeros_backend.service.LocalPortfolioService;
import java.time.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class HostedFullInviteGateTest {
    private static final Instant NOW=Instant.parse("2026-12-30T09:00:00Z");
    private static HostedBetaPolicy full(){
        var env=HostedBetaPolicyTest.valid(NOW);
        env.setActiveProfiles("hosted-pilot","hosted-invite-full");
        env.setProperty("careeros.beta.enabled","false");
        env.setProperty("careeros.full-invite.enabled","true");
        env.setProperty("careeros.release.mode","hosted-invite-full");
        for(String flag:List.of("privacy-review-ack","full-data-drill-ack","deterministic-features-ack","hosted-email-drill-ack","operator-retention-ack"))env.setProperty("careeros.full-invite."+flag,"true");
        return HostedBetaPolicy.from(env,Clock.fixed(NOW,ZoneOffset.UTC));
    }
    private static int call(HostedBetaPolicy policy,String verb,String path,String query,String mime,byte[] body,String consent)throws Exception{
        var req=new MockHttpServletRequest(verb,path);
        req.setQueryString(query);
        if(mime!=null)req.setContentType(mime);
        if(body!=null)req.setContent(body);
        if(consent!=null)req.addHeader(HostedFullInviteGate.OWN_RESUME_HEADER,consent);
        var res=new MockHttpServletResponse();
        if(HostedFullInviteGate.allowRequest(policy,req,res))return 204;
        return res.getStatus();
    }
    private static byte[] json(String value){return value.getBytes(StandardCharsets.UTF_8);}
    @Test void positiveExactRoutesAndMethodsButNoProviderLegacyOrThirdPartyPaths()throws Exception{
        var beta=full();
        for(String path:List.of("/dashboard","/api/student-profile/student%40fixture-college.edu","/api/portfolio/me","/api/applications/me","/api/interview-practice/bank","/api/career-explorer/saved","/api/resume-portfolio","/api/resumes/file"))
            assertEquals(204,call(beta,"GET",path,null,null,null,null),path);
        for(String path:List.of("/admin","/api/auth/signup","/api/jobs/search","/api/internships/search","/api/project-evidence/analyze","/api/ai/copilot/generate","/api/resume-analysis/preview","/api/resume-analysis/preview/editable","/api/privacy/erase","/api/projects/create-and-analyze","/api/portfolio/me/../x","/api/%70ortfolio/me"))
            assertEquals(403,call(beta,"POST",path,null,"application/json",json("{}"),null),path);
        assertEquals(403,call(beta,"GET","/admin",null,null,null,null));
        assertTrue(HostedFullInviteGate.allowMethod(beta,"LocalPortfolioController","createOwn"));
        assertFalse(HostedFullInviteGate.allowMethod(beta,"ProjectController","createAndAnalyze"));
        assertTrue(HostedFullInviteGate.allowMethod(beta,"CentralAiController","status"));
        assertFalse(HostedFullInviteGate.allowMethod(beta,"CentralAiController","generate"));
        assertFalse(HostedFullInviteGate.allowMethod(beta,"ResumePreviewController","editableUpload"));
        assertFalse(HostedFullInviteGate.allowMethod(HostedBetaPolicyTest.fixture(NOW,Clock.fixed(NOW,ZoneOffset.UTC)),"LocalPortfolioController","createOwn"));
    }
    @Test void queryFieldsSingleValuedCanonicalAndExplicitEmptyBodyPost()throws Exception{
        var beta=full();
        assertEquals(204,call(beta,"PUT","/api/applications/example","status=APPLIED&expectedRevision=1",null,null,null));
        for(String q:List.of("status=APPLIED","status=APPLIED&expectedRevision=1&expectedRevision=2","status=APPLIED&expectedRevision=1&extra=x","status=APPLIED&expectedRevision=no","status=APPLIED&expectedRevision=1&%73tatus=OTHER"))
            assertEquals(403,call(beta,"PUT","/api/applications/example",q,null,null,null),q);
        assertEquals(204,call(beta,"POST","/api/resume-analysis/me","targetRole=Software+Engineer","application/json",json("{}"),null));
        assertEquals(400,call(beta,"POST","/api/resume-analysis/me",null,"application/json",json("{\"unexpected\":true}"),null));
        assertEquals(204,call(beta,"POST","/api/resume-analysis/preview/editable-saved","recordId=primary&revision=2026-12-30T10%3A00%3A00",null,null,null));
        assertEquals(403,call(beta,"POST","/api/resume-analysis/preview/editable-saved","recordId=primary",null,null,null));
    }
    @Test void pdfExplicitConsentAndBoundsOnlyForOwnedPersistedRoutes()throws Exception{
        var beta=full();
        for(String p:List.of("/api/resumes/upload","/api/resume-portfolio")){
            assertEquals(204,call(beta,"POST",p,null,"multipart/form-data; boundary=fixture",json("fixture"),"true"));
            assertEquals(400,call(beta,"POST",p,null,"multipart/form-data; boundary=fixture",json("fixture"),null));
            assertEquals(400,call(beta,"POST",p,null,"multipart/form-data; boundary=fixture",new byte[3*1024*1024+1],"true"));
        }
        var req=new MockHttpServletRequest("POST","/api/resume-portfolio");req.addHeader("X-CSRF-TOKEN","synthetic");
        req.addHeader(HostedFullInviteGate.OWN_RESUME_HEADER,"true");var res=new MockHttpServletResponse();
        new ResumePreviewAdmission.Early(true,true,true).doFilter(req,res,(r,s)->((MockHttpServletResponse)s).setStatus(204));
        assertEquals(204,res.getStatus());
        var preview=new MockHttpServletRequest("POST","/api/resume-analysis/preview");preview.addHeader("X-CSRF-TOKEN","synthetic");preview.addHeader(HostedFullInviteGate.OWN_RESUME_HEADER,"true");
        var blocked=new MockHttpServletResponse();new ResumePreviewAdmission.Early(true,true,true).doFilter(preview,blocked,(r,s)->((MockHttpServletResponse)s).setStatus(204));
        assertEquals(403,blocked.getStatus());
        var defaultGate=new MockHttpServletResponse();new ResumePreviewAdmission.Early(true,true).doFilter(req,defaultGate,(r,s)->((MockHttpServletResponse)s).setStatus(204));
        assertEquals(403,defaultGate.getStatus());
    }
    @Test void refinedEditableSaveUsesStrictOwnConsentAndRevisionGates()throws Exception{
        var beta=full();String create="/api/resume-portfolio/refined",item="/api/resume-portfolio/11111111-1111-4111-8111-111111111111/refined";
        assertEquals(204,call(beta,"GET",item,null,null,null,null));
        assertEquals(204,call(beta,"POST",create,null,"application/json",json("{}"),"true"));
        assertEquals(400,call(beta,"POST",create,null,"application/json",json("{}"),null));
        assertEquals(400,call(beta,"PUT",item,null,"application/json",json("{}"),"false"));
        assertEquals(204,call(beta,"PUT",item,null,"application/json",json("{}"),"true"));
        assertEquals(400,call(beta,"POST",create,null,"application/json",new byte[128*1024+1],"true"));
        assertEquals(204,call(beta,"DELETE",item,"expectedRevision=1",null,null,null));
        assertEquals(403,call(beta,"DELETE",item,null,null,null,null));
        assertEquals(403,call(beta,"GET",item,"email=foreign",null,null,null));
        assertTrue(HostedFullInviteGate.allowMethod(beta,"ResumePortfolioController","createRefinedOwn"));
        assertFalse(HostedFullInviteGate.allowMethod(HostedBetaPolicyTest.fixture(NOW,Clock.fixed(NOW,ZoneOffset.UTC)),"ResumePortfolioController","createRefinedOwn"));
        var mapper=JsonMapper.builder().build();
        var type=com.careeros.careeros_backend.service.RefinedResumeData.SaveRequest.class;
        String valid="{\"operationId\":\"11111111-1111-4111-8111-111111111111\",\"expectedRevision\":null,\"label\":\"Fictional\",\"text\":\"Fictional Resume\",\"template\":\"MODERN\",\"fontFamily\":\"SANS\",\"bodySize\":11,\"heading\":\"LINE\",\"approved\":true}";
        assertDoesNotThrow(()->HostedFullInviteBodyGate.validate("ResumePortfolioController","createRefinedOwn",type,mapper.readTree(valid)));
        assertDoesNotThrow(()->com.careeros.careeros_backend.service.RefinedResumeData.validateRequestShape(mapper.readTree(valid)));
        assertThrows(ResponseStatusException.class,()->com.careeros.careeros_backend.service.RefinedResumeData.validateRequestShape(mapper.readTree(valid.replace("\"approved\":true","\"approved\":\"true\""))));
        assertThrows(ResponseStatusException.class,()->com.careeros.careeros_backend.service.RefinedResumeData.validateRequestShape(mapper.readTree(valid.substring(0,valid.length()-1)+",\"ownerAccountId\":\"other\"}")));
    }
    @Test void topLevelUnknownAssignmentRejectedAndNestedRequestBounded(){
        var j=JsonMapper.builder().build();
        assertDoesNotThrow(()->HostedFullInviteBodyGate.validate("StudentProfileController","saveProfile",StudentProfileRequest.class,j.readTree("{\"fullName\":\"Fictional student\",\"phoneNumber\":\"\",\"weeklyHours\":0}")));
        assertThrows(ResponseStatusException.class,()->HostedFullInviteBodyGate.validate("StudentProfileController","saveProfile",StudentProfileRequest.class,j.readTree("{\"ownerAccountId\":\"other\"}")));
        assertThrows(ResponseStatusException.class,()->HostedFullInviteBodyGate.validate("LocalPortfolioController","createOwn",LocalPortfolioService.Request.class,j.readTree("{\"unknown\":true}")));
        assertThrows(ResponseStatusException.class,()->HostedFullInviteBodyGate.validate("ApplicationController","addApplication",ApplicationRequest.class,j.readTree("{\"contacts\":[{\"id\":\"fake\",\"name\":\"Fake\",\"unexpected\":true}]}")));
        assertEquals(128*1024,HostedFullInviteGate.jsonCap("ResumeBuilderController","saveOwn"));
        assertEquals(8192,HostedFullInviteGate.jsonCap("StudentProfileController","saveProfile"));
        assertEquals(8192,HostedFullInviteGate.jsonCap("CentralAiController","generate"));
    }
    @Test void approvedEmailSignupAndVerificationHaveDistinctStrictShapes(){
        var j=tools.jackson.databind.json.JsonMapper.builder().build();
        var signup=com.careeros.careeros_backend.service.HostedBetaAccountService.Signup.class;
        var verify=com.careeros.careeros_backend.controller.AuthController.VerificationRequest.class;
        String email="{\"email\":\"fictional@fixture-college.edu\",\"fullName\":\"Fictional\",\"adult\":true,\"privacyVersion\":\"full-v1\"}";
        assertDoesNotThrow(()->HostedFullInviteBodyGate.validate("HostedBetaController","signup",signup,j.readTree(email),true));
        assertThrows(ResponseStatusException.class,()->HostedFullInviteBodyGate.validate("HostedBetaController","signup",signup,j.readTree(email),false));
        for(String extra:List.of(",\"inviteToken\":\"ignored\"}",",\"password\":\"ignored\"}",",\"role\":\"ADMIN\"}"))assertThrows(ResponseStatusException.class,()->HostedFullInviteBodyGate.validate("HostedBetaController","signup",signup,j.readTree(email.substring(0,email.length()-1)+extra),true));
        String basic="{\"token\":\"fixture\",\"newPassword\":\"fictional\"}";
        String consent=basic.substring(0,basic.length()-1)+",\"fullName\":\"Actual owner\",\"adult\":true,\"privacyVersion\":\"full-v1\"}";
        assertDoesNotThrow(()->HostedFullInviteBodyGate.validate("AuthController","confirmVerification",verify,j.readTree(consent),true));
        assertThrows(ResponseStatusException.class,()->HostedFullInviteBodyGate.validate("AuthController","confirmVerification",verify,j.readTree(basic),true));
        assertThrows(ResponseStatusException.class,()->HostedFullInviteBodyGate.validate("AuthController","confirmVerification",verify,j.readTree(consent),false));
        assertDoesNotThrow(()->HostedFullInviteBodyGate.validate("AuthController","confirmVerification",verify,j.readTree(basic),false));
        assertThrows(ResponseStatusException.class,()->HostedFullInviteBodyGate.validate("AuthController","confirmReset",verify,j.readTree(consent),true));
    }
}

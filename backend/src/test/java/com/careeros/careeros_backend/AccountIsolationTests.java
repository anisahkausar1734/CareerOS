package com.careeros.careeros_backend;

import com.careeros.careeros_backend.config.LocalApiReleaseGate;
import com.careeros.careeros_backend.config.SecurityConfig;
import com.careeros.careeros_backend.controller.*;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.*;
import com.careeros.careeros_backend.security.*;
import com.careeros.careeros_backend.security.OwnershipGuard;
import com.careeros.careeros_backend.service.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import java.io.ByteArrayOutputStream;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real MVC filters/controllers/services, synthetic in-memory repository doubles; no MongoDB or external services. */
@WebMvcTest(controllers={PrivacyController.class,CompanyReadinessController.class,InternshipReadinessController.class,AuthController.class,StudentProfileController.class,ApplicationController.class,ApplicationResumeAssociationController.class,ResumeController.class,AdminDashboardController.class,ResumeRefinementController.class,ProjectController.class,InterviewController.class,InterviewPracticeController.class,CentralAiController.class,GuidedPlanController.class,LocalProgressObservationController.class,CareerExplorerSavedController.class,ProfessionalRecordsController.class,HelpFeedbackController.class,NotificationController.class,GeminiController.class, JobRecommendationController.class, InternshipController.class, SkillGapController.class, LocalRoadmapController.class, LocalResumeReviewController.class, ResumePreviewController.class, ResumePortfolioController.class, ResumeBuilderController.class, LocalOpportunityController.class, LearningResourceController.class, YouTubeController.class, ResumePdfController.class, LocalPortfolioController.class, PublicRepositoryEvidenceController.class, LocalCareerCopilotController.class, LocalInternshipAnalysisController.class}, properties={"server.address=127.0.0.1","careeros.allowed-origins=http://localhost:5173","careeros.auth.allow-unverified-local=true","careeros.privacy.single-instance-erase=false"})
@Import({SecurityConfig.class,LocalApiReleaseGate.class,AuthService.class,StudentProfileService.class,ApplicationService.class,ApplicationResumeAssociationService.class,InterviewPracticeService.class,InterviewPracticeBank.class,CentralAiService.class,CentralAiPolicy.class,AiFeatureContext.class,AiThreadService.class,GuidedPlanService.class,GuidedPlanContext.class,CareerProgressMetrics.class,LocalProgressObservationService.class,CareerExplorerSavedService.class,ProfessionalRecordsService.class,HelpFeedbackService.class,NotificationService.class,ResumeService.class,ResumePdfService.class,AttemptLimiter.class,OwnershipGuard.class,JobRecommendationService.class,InternshipRecommendationService.class,JSearchErrorHandler.class, LocalSkillGapService.class, LocalRoadmapService.class, LocalResumeReviewService.class, ResumePreviewService.class, LocalOpportunityService.class, LearningResourceService.class, LocalPortfolioService.class, LocalCareerCopilotService.class, LocalInternshipAnalysisService.class, LocalAccountPolicy.class, AuthSessionGuard.class, AccountActionsService.class,AccountIsolationTests.TestSerialGateConfig.class})
class AccountIsolationTests {
    // Exercises the legacy same-process serialization independently of the real destructive release gate.
    @org.springframework.boot.test.context.TestConfiguration(proxyBeanMethods=false)
    static class TestSerialGateConfig {
        @org.springframework.context.annotation.Bean LocalPrivacySerialGate testSerialGate(){return new LocalPrivacySerialGate();}
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PasswordEncoder encoder;
    @MockitoBean CompanyReadinessService companyReadiness;
    @MockitoBean InternshipReadinessService internshipReadiness;
    @MockitoBean UserRepository users;
    @MockitoBean LocalPrivacyService privacy;
    @MockitoBean AuthRateStore authRateStore;
    @MockitoBean AccountTokenStore accountTokens;
    @MockitoBean AccountCredentialStore accountCredentials;
    @MockitoBean AccountMailDelivery accountMail;
    private final Map<String,AccountToken> tokenMap=new HashMap<>();
    private final Map<String,String> mailCodes=new HashMap<>();
    @MockitoBean StudentProfileRepository profiles;
    @MockitoBean org.springframework.data.mongodb.core.MongoTemplate mongo;
    @MockitoBean ApplicationRepository applications;
    @MockitoBean ResumeRepository resumes;
    @MockitoBean ResumePortfolioService portfolio;
    @MockitoBean ResumeBuilderService resumeBuilder;
    @MockitoBean ResumePrivacyLifecycle resumePrivacy;
    @MockitoBean ProjectRepository projects;
    @MockitoBean InterviewSessionRepository interviews;
    @MockitoBean ResumeRefinementRepository refinements;
    @MockitoBean AdminDashboardService admin;
    @MockitoBean ResumeRefinementService refinementService;
    @MockitoBean ProjectService projectService;
    @MockitoBean PublicRepositoryEvidenceService publicEvidence;
    @MockitoBean InterviewService interviewService;
    @MockitoBean GeminiService gemini;
    @MockitoBean CentralAiProvider centralAiProvider;
    @MockitoBean CentralAiQuota centralAiQuota;
    @MockitoBean CentralAiIntegrity centralAiIntegrity;
    @MockitoBean JSearchJobProvider jobProvider;
    @MockitoBean YouTubeService youtubeService;
    @MockitoBean SkillGapAnalysisRepository skillGapReports;
    @MockitoBean LocalRoadmapCompletionRepository roadmapCompletions;
    private final Map<String,LocalRoadmapCompletion> roadmapMap=new HashMap<>();
    private final Map<String,SkillGapAnalysis> skillGapMap=new HashMap<>();
    private final Map<String,User> userMap = new HashMap<>();
    private final Map<String,StudentProfile> profileMap = new HashMap<>();
    private final Map<String,Resume> resumeMap = new HashMap<>();
    private final Map<String,Project> projectMap=new HashMap<>();
    private final Map<String,Application> appMap = new HashMap<>();
    // Each test uses independent fictional accounts/addresses, preserving the real production limiter.
    private static final java.util.concurrent.atomic.AtomicInteger FIXTURE_IP=new java.util.concurrent.atomic.AtomicInteger(1);
    private final String testAddress="192.0.2."+FIXTURE_IP.getAndIncrement();
    private final String A="student-a-"+UUID.randomUUID()+"@example.test", B="student-b-"+UUID.randomUUID()+"@example.test", PASS="SyntheticPass123!";
    record Session(MockHttpSession cookie, String csrf) {}
    @BeforeEach void fixtures(){
        doAnswer(i->{String email=i.getArgument(0),accountId=i.getArgument(1),purpose=i.getArgument(2),digest=i.getArgument(3);long version=i.getArgument(4);java.time.Instant expires=i.getArgument(5);tokenMap.put(email+"|"+purpose,new AccountToken(email+"|"+purpose,email,accountId,purpose,digest,version,expires));return null;}).when(accountTokens).issue(anyString(),anyString(),anyString(),anyString(),anyLong(),any());
        when(accountTokens.consume(anyString(),anyString(),any())).thenAnswer(i->{String purpose=i.getArgument(0),digest=i.getArgument(1);java.time.Instant now=i.getArgument(2);var found=tokenMap.values().stream().filter(t->t.purpose().equals(purpose)&&t.digest().equals(digest)&&t.expiresAt().isAfter(now)).findFirst();found.ifPresent(t->tokenMap.remove(t.id()));return found;});
        when(accountCredentials.replace(anyString(),anyLong(),anyString(),anyBoolean())).thenAnswer(i->{String id=i.getArgument(0);long expected=i.getArgument(1);String hash=i.getArgument(2);boolean verify=i.getArgument(3);User u=userMap.values().stream().filter(x->id.equals(x.getId())).findFirst().orElse(null);if(u==null||AccountCredentialStore.version(u)!=expected)return false;u.setPassword(hash);u.setAuthVersion(expected+1);if(verify)u.setIsEmailVerified(true);return true;});
        doAnswer(i->{mailCodes.put(i.getArgument(0)+"|"+i.getArgument(1),i.getArgument(2));return null;}).when(accountMail).send(anyString(),anyString(),anyString());

        when(roadmapCompletions.findByIdInAndEmailAndOwnerAccountId(anyCollection(),anyString(),nullable(String.class))).thenAnswer(i->{
            Collection<String> ids=i.getArgument(0);String email=i.getArgument(1),owner=i.getArgument(2);return roadmapMap.values().stream().filter(r->ids.contains(r.id())&&email.equals(r.email())&&Objects.equals(owner,r.ownerAccountId())).toList();});
        when(roadmapCompletions.insert(any(LocalRoadmapCompletion.class))).thenAnswer(i->{LocalRoadmapCompletion r=i.getArgument(0);if(roadmapMap.containsKey(r.id()))throw duplicate();roadmapMap.put(r.id(),r);return r;});
        when(roadmapCompletions.deleteByIdAndEmailAndOwnerAccountId(anyString(),anyString(),nullable(String.class))).thenAnswer(i->{LocalRoadmapCompletion r=roadmapMap.get(i.getArgument(0));if(r==null||!r.email().equals(i.getArgument(1))||!Objects.equals(r.ownerAccountId(),i.getArgument(2)))return 0L;roadmapMap.remove(r.id());return 1L;});
        when(skillGapReports.findByEmailAndOwnerAccountId(anyString(),nullable(String.class))).thenAnswer(i->Optional.ofNullable(skillGapMap.get(i.getArgument(0))).filter(r->Objects.equals(r.getOwnerAccountId(),i.getArgument(1))));
        when(skillGapReports.insert(any(SkillGapAnalysis.class))).thenAnswer(i->{SkillGapAnalysis r=i.getArgument(0);if(skillGapMap.containsKey(r.getEmail()))throw duplicate();r.setId(UUID.randomUUID().toString());skillGapMap.put(r.getEmail(),r);return r;});
        when(mongo.findAndReplace(any(org.springframework.data.mongodb.core.query.Query.class),any(SkillGapAnalysis.class))).thenAnswer(i->{var q=(org.springframework.data.mongodb.core.query.Query)i.getArgument(0);SkillGapAnalysis old=matching(skillGapMap,q);if(old==null)return null;SkillGapAnalysis row=i.getArgument(1);row.setId(old.getId());skillGapMap.put(row.getEmail(),row);return old;});
        when(users.findByEmail(anyString())).thenAnswer(i->Optional.ofNullable(userMap.get(i.getArgument(0))));
        when(users.findById(anyString())).thenAnswer(i->userMap.values().stream().filter(u->u.getId().equals(i.getArgument(0))).findFirst());
        when(users.existsByEmail(anyString())).thenAnswer(i->userMap.containsKey(i.getArgument(0)));
        when(users.save(any(User.class))).thenAnswer(i->{User u=i.getArgument(0);if(u.getId()==null)u.setId(UUID.randomUUID().toString());userMap.put(u.getEmail(),u);return u;});
        when(profiles.findByEmailAndOwnerAccountId(anyString(),nullable(String.class))).thenAnswer(i->Optional.ofNullable(profileMap.get(i.getArgument(0))).filter(p->Objects.equals(p.getOwnerAccountId(),i.getArgument(1))));
        when(profiles.findNameForOwner(anyString(),nullable(String.class))).thenAnswer(i->Optional.ofNullable(profileMap.get(i.getArgument(0)))
            .filter(p->Objects.equals(p.getOwnerAccountId(),i.getArgument(1))).map(p->StudentProfile.builder().email(p.getEmail()).ownerAccountId(p.getOwnerAccountId()).fullName(p.getFullName()).build()));
        when(profiles.insert(any(StudentProfile.class))).thenAnswer(i->{StudentProfile p=i.getArgument(0);if(profileMap.containsKey(p.getEmail()))throw duplicate();p.setId(UUID.randomUUID().toString());profileMap.put(p.getEmail(),p);return p;});
        when(resumes.findByEmailAndOwnerAccountId(anyString(),nullable(String.class))).thenAnswer(i->Optional.ofNullable(resumeMap.get(i.getArgument(0))).filter(r->Objects.equals(r.getOwnerAccountId(),i.getArgument(1))));
        when(resumes.insert(any(Resume.class))).thenAnswer(i->{Resume r=i.getArgument(0);if(resumeMap.containsKey(r.getEmail()))throw duplicate();r.setId(UUID.randomUUID().toString());resumeMap.put(r.getEmail(),r);return r;});
        when(resumes.existsByEmailAndOwnerAccountIdAndPdfBytesIsNotNull(anyString(),nullable(String.class))).thenAnswer(i->Optional.ofNullable(resumeMap.get(i.getArgument(0))).filter(r->Objects.equals(r.getOwnerAccountId(),i.getArgument(1))&&r.getPdfBytes()!=null).isPresent());
        when(projects.findAllOwned(anyString(),anyList())).thenAnswer(i->{List<String> owners=i.getArgument(1);return projectMap.values().stream().filter(p->p.getEmail().equals(i.getArgument(0))&&owners.stream().anyMatch(o->Objects.equals(o,p.getOwnerAccountId()))).toList();});
        when(projects.findOwnedById(anyString(),anyString(),anyList())).thenAnswer(i->{List<String> owners=i.getArgument(2);return Optional.ofNullable(projectMap.get(i.getArgument(1))).filter(p->p.getEmail().equals(i.getArgument(0))&&owners.stream().anyMatch(o->Objects.equals(o,p.getOwnerAccountId())));});
        when(projects.insert(any(Project.class))).thenAnswer(i->{Project p=i.getArgument(0);if(p.getId()==null)p.setId(UUID.randomUUID().toString());if(projectMap.containsKey(p.getId()))throw duplicate();projectMap.put(p.getId(),p);return p;});
        when(applications.insert(any(Application.class))).thenAnswer(i->{Application a=i.getArgument(0);if(a.getId()==null)a.setId(UUID.randomUUID().toString());if(appMap.containsKey(a.getId()))throw duplicate();appMap.put(a.getId(),a);return a;});
        when(applications.findOwnedById(anyString(),anyString(),anyList())).thenAnswer(i->{List<String> owners=i.getArgument(2);return Optional.ofNullable(appMap.get(i.getArgument(1))).filter(a->a.getEmail().equals(i.getArgument(0))&&owners.stream().anyMatch(o->Objects.equals(o,a.getOwnerAccountId())));});
        when(applications.findAllOwned(anyString(),anyList())).thenAnswer(i->{List<String> owners=i.getArgument(1);return appMap.values().stream().filter(a->a.getEmail().equals(i.getArgument(0))&&owners.stream().anyMatch(o->Objects.equals(o,a.getOwnerAccountId()))).toList();});
        when(mongo.findAndModify(any(org.springframework.data.mongodb.core.query.Query.class),any(org.springframework.data.mongodb.core.query.Update.class),any(org.springframework.data.mongodb.core.FindAndModifyOptions.class),eq(StudentProfile.class))).thenAnswer(i->modify(profileMap,i.getArgument(0),i.getArgument(1)));
        when(mongo.findAndModify(any(org.springframework.data.mongodb.core.query.Query.class),any(org.springframework.data.mongodb.core.query.Update.class),any(org.springframework.data.mongodb.core.FindAndModifyOptions.class),eq(Resume.class))).thenAnswer(i->modify(resumeMap,i.getArgument(0),i.getArgument(1)));
        when(mongo.findAndModify(any(org.springframework.data.mongodb.core.query.Query.class),any(org.springframework.data.mongodb.core.query.Update.class),any(org.springframework.data.mongodb.core.FindAndModifyOptions.class),eq(Project.class))).thenAnswer(i->modify(projectMap,i.getArgument(0),i.getArgument(1)));
        when(mongo.findAndModify(any(org.springframework.data.mongodb.core.query.Query.class),any(org.springframework.data.mongodb.core.query.Update.class),any(org.springframework.data.mongodb.core.FindAndModifyOptions.class),eq(Application.class))).thenAnswer(i->modify(appMap,i.getArgument(0),i.getArgument(1)));
        when(mongo.remove(any(org.springframework.data.mongodb.core.query.Query.class),eq(Resume.class))).thenAnswer(i->remove(resumeMap,i.getArgument(0)));
        when(mongo.remove(any(org.springframework.data.mongodb.core.query.Query.class),eq(Project.class))).thenAnswer(i->remove(projectMap,i.getArgument(0)));
        when(mongo.remove(any(org.springframework.data.mongodb.core.query.Query.class),eq(Application.class))).thenAnswer(i->remove(appMap,i.getArgument(0)));
    }
    private static org.springframework.dao.DuplicateKeyException duplicate(){return new org.springframework.dao.DuplicateKeyException("fictional duplicate");}
    private static Object field(Object row,String name){
        try{var f=row.getClass().getDeclaredField(name.equals("_id")?"id":name);f.setAccessible(true);return f.get(row);}
        catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private static boolean matches(Object row,org.bson.Document query){
        for(var entry:query.entrySet()){
            String key=entry.getKey();Object value=entry.getValue();
            if("$and".equals(key)||"$or".equals(key)){
                @SuppressWarnings("unchecked") List<org.bson.Document> clauses=(List<org.bson.Document>)value;
                if("$and".equals(key)?!clauses.stream().allMatch(q->matches(row,q)):!clauses.stream().anyMatch(q->matches(row,q)))return false;
            }else if(!Objects.equals(field(row,key),value))return false;
        }return true;
    }
    private static <T>T matching(Map<String,T> rows,org.springframework.data.mongodb.core.query.Query q){return rows.values().stream().filter(r->matches(r,q.getQueryObject())).findFirst().orElse(null);}
    private static <T>T modify(Map<String,T> rows,org.springframework.data.mongodb.core.query.Query q,org.springframework.data.mongodb.core.query.Update update){
        T row=matching(rows,q);if(row==null)return null;org.bson.Document values=(org.bson.Document)update.getUpdateObject().get("$set");
        if(values!=null)values.forEach((name,value)->{try{var f=row.getClass().getDeclaredField(name);f.setAccessible(true);f.set(row,value);}catch(ReflectiveOperationException e){throw new AssertionError(e);}});
        org.bson.Document removed=(org.bson.Document)update.getUpdateObject().get("$unset");
        if(removed!=null)removed.forEach((name,value)->{try{var f=row.getClass().getDeclaredField(name);f.setAccessible(true);f.set(row,null);}catch(ReflectiveOperationException e){throw new AssertionError(e);}});
        return row;
    }
    private static <T>com.mongodb.client.result.DeleteResult remove(Map<String,T> rows,org.springframework.data.mongodb.core.query.Query q){
        long before=rows.size();rows.values().removeIf(row->matches(row,q.getQueryObject()));return com.mongodb.client.result.DeleteResult.acknowledged(before-rows.size());
    }
    private void seedProfile(String email,StudentProfile p){p.setId(UUID.randomUUID().toString());p.setOwnerAccountId(userMap.get(email).getId());profileMap.put(email,p);}
    private Session csrf(MockHttpSession existing) throws Exception {
        var req=get("/api/auth/csrf");if(existing!=null)req.session(existing);
        MvcResult r=mvc.perform(req).andExpect(status().isOk()).andReturn();
        return new Session((MockHttpSession)r.getRequest().getSession(false), mapper.readTree(r.getResponse().getContentAsString()).get("token").asText());
    }
    private Session registerAndLogin(String email) throws Exception {
        Session guest=csrf(null);
        when(accountMail.availableFor(email)).thenReturn(true);
        String signup=mapper.writeValueAsString(Map.of("fullName","Fictional student","email",email,"role","ADMIN"));
        mvc.perform(post("/api/auth/signup").with(r->{r.setRemoteAddr(testAddress);return r;}).session(guest.cookie()).header("X-CSRF-TOKEN",guest.csrf()).contentType("application/json").content(signup)).andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("STUDENT")).andExpect(jsonPath("$.password").doesNotExist());
        assertEquals("STUDENT", userMap.get(email).getRole());assertNotNull(userMap.get(email).getPassword());assertFalse(encoder.matches(PASS,userMap.get(email).getPassword()));
        assertFalse(userMap.get(email).getIsEmailVerified());
        String code=mailCodes.get(email+"|VERIFY");assertNotNull(code);
        guestPost("/api/auth/verification/confirm",guest,Map.of("token",code,"newPassword",PASS),200);
        assertTrue(userMap.get(email).getIsEmailVerified());assertTrue(encoder.matches(PASS,userMap.get(email).getPassword()));
        guest=csrf(null);
        String login=mapper.writeValueAsString(Map.of("email",email,"password",PASS));
        MvcResult logged=mvc.perform(post("/api/auth/login").with(r->{r.setRemoteAddr(testAddress);return r;}).session(guest.cookie()).header("X-CSRF-TOKEN",guest.csrf()).contentType("application/json").content(login)).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email)).andReturn();
        MockHttpSession signed=(MockHttpSession)logged.getRequest().getSession(false);assertNotEquals(guest.cookie().getId(),signed.getId());
        return csrf(signed);
    }
    private String profile(String email,String studentId)throws Exception{return mapper.writeValueAsString(Map.of("fullName","Fictional student","email",email,"studentId",studentId,"collegeName","Example College","skills",List.of("Java"),"hasResume",true));}
    @Test void yearAwareProfilePreferencesArePrivateAndValidated() throws Exception {
        Session a=registerAndLogin(A), b=registerAndLogin(B);
        var body=mapper.createObjectNode().put("fullName","Fictional explorer").put("currentYear","first year").put("exploring",true).put("dreamRole","Unwanted role").put("weeklyHours",0);
        body.putArray("interests").add(" Robotics ").add("Robotics");
        mvc.perform(post("/api/student-profile").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(body.toString())).andExpect(status().isBadRequest());
        body.putArray("interests").add(" Robotics ");
        body.put("nextGoal","EXPLORE_CAREERS");
        mvc.perform(post("/api/student-profile").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(body.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.currentYear").value("1st Year")).andExpect(jsonPath("$.exploring").value(true)).andExpect(jsonPath("$.dreamRole").doesNotExist()).andExpect(jsonPath("$.weeklyHours").value(0)).andExpect(jsonPath("$.interests.length()").value(1)).andExpect(jsonPath("$.nextGoal").value("EXPLORE_CAREERS"));
        mvc.perform(get("/api/student-profile/"+A).session(b.cookie())).andExpect(status().isForbidden());
        body.put("nextGoal","unbounded private free text");
        mvc.perform(put("/api/student-profile/"+A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(body.toString())).andExpect(status().isBadRequest());
        body.remove("nextGoal"); // older client omits; preference stays.
        body.put("weeklyHours",41);
        mvc.perform(put("/api/student-profile/"+A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(body.toString())).andExpect(status().isBadRequest());
        body.put("weeklyHours",3).put("currentYear","final year").put("exploring",false).put("dreamRole","Backend Developer");
        mvc.perform(put("/api/student-profile/"+A).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(body.toString())).andExpect(status().isForbidden());
        mvc.perform(put("/api/student-profile/"+A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(body.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.currentYear").value("4th Year")).andExpect(jsonPath("$.exploring").value(false)).andExpect(jsonPath("$.dreamRole").value("Backend Developer")).andExpect(jsonPath("$.weeklyHours").value(3)).andExpect(jsonPath("$.nextGoal").value("EXPLORE_CAREERS"));
        mvc.perform(post("/api/student-profile").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(profile(B,"SYNTH-002"))).andExpect(status().isOk()).andExpect(jsonPath("$.currentYear").value("Unknown")).andExpect(jsonPath("$.exploring").value(true)).andExpect(jsonPath("$.weeklyHours").doesNotExist());
        assertEquals(3,profileMap.get(A).getWeeklyHours());
        body.put("nextGoal","FIND_INTERNSHIP");
        mvc.perform(put("/api/student-profile/"+A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(body.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.nextGoal").value("FIND_INTERNSHIP"));
        body.put("nextGoal","");
        mvc.perform(put("/api/student-profile/"+A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(body.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.nextGoal").doesNotExist());
        assertNull(profileMap.get(B).getNextGoal());
    }
    @Test void multipleGoalsRoundTripAndLegacyScalarCompatibility() throws Exception {
        Session a=registerAndLogin(A), b=registerAndLogin(B);
        var body=mapper.createObjectNode().put("fullName","Fictional explorer").put("exploring",true).put("nextGoal","LEARN_SKILLS");
        body.putArray("nextGoals").add("LEARN_SKILLS").add("BUILD_PROJECTS").add("FIND_INTERNSHIP");
        mvc.perform(post("/api/student-profile").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(body.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.nextGoal").value("LEARN_SKILLS")).andExpect(jsonPath("$.nextGoals[2]").value("FIND_INTERNSHIP"));
        mvc.perform(get("/api/student-profile/"+A).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.nextGoals.length()").value(3));
        mvc.perform(get("/api/student-profile/"+A).session(b.cookie())).andExpect(status().isForbidden());
        assertEquals(List.of("LEARN_SKILLS","BUILD_PROJECTS","FIND_INTERNSHIP"),profileMap.get(A).getNextGoals());
        for(var bad:List.of(List.of("LEARN_SKILLS","NOT_SURE"),List.of("LEARN_SKILLS","LEARN_SKILLS"),List.of("LEARN_SKILLS","unknown"),List.of("BUILD_PROJECTS","LEARN_SKILLS"))){
            var arr=body.putArray("nextGoals");bad.forEach(arr::add);
            mvc.perform(put("/api/student-profile/"+A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(body.toString())).andExpect(status().isBadRequest());
        }
        assertEquals(List.of("LEARN_SKILLS","BUILD_PROJECTS","FIND_INTERNSHIP"),profileMap.get(A).getNextGoals());
        body.remove("nextGoals"); // unchanged older scalar does not wipe selections
        mvc.perform(put("/api/student-profile/"+A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(body.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.nextGoals.length()").value(3));
        body.remove("nextGoal"); // omitted scalar/list keeps selections
        mvc.perform(put("/api/student-profile/"+A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(body.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.nextGoals.length()").value(3));
        body.put("nextGoal","BUILD_PROJECTS");body.putArray("nextGoals").add("BUILD_PROJECTS").add("LEARN_SKILLS");
        mvc.perform(put("/api/student-profile/"+A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(body.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.nextGoals[0]").value("BUILD_PROJECTS"));
        body.remove("nextGoals");body.put("nextGoal","NOT_SURE");
        mvc.perform(put("/api/student-profile/"+A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(body.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.nextGoals.length()").value(1)).andExpect(jsonPath("$.nextGoals[0]").value("NOT_SURE"));
        body.put("nextGoal","");body.putArray("nextGoals");
        mvc.perform(put("/api/student-profile/"+A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(body.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.nextGoal").doesNotExist()).andExpect(jsonPath("$.nextGoals.length()").value(0));
        assertEquals(List.of(),profileMap.get(A).getNextGoals());
    }
    @Test void strictSameEmailReRegistrationCannotReadOrDeleteOldIncarnation() throws Exception {
        Session old=registerAndLogin(A);String oldId=userMap.get(A).getId();
        mvc.perform(post("/api/student-profile").session(old.cookie()).header("X-CSRF-TOKEN",old.csrf()).contentType("application/json").content(profile(A,"OLD-PRIVATE"))).andExpect(status().isOk());
        assertEquals(oldId,profileMap.get(A).getOwnerAccountId());
        MockMultipartFile pdf=new MockMultipartFile("file","fictional.pdf","application/pdf",textPdf("Old fictional private PDF"));
        mvc.perform(multipart("/api/resumes/upload").file(pdf).param("email",A).session(old.cookie()).header("X-CSRF-TOKEN",old.csrf())).andExpect(status().isOk());
        assertEquals(oldId,resumeMap.get(A).getOwnerAccountId());
        projectMap.put("fictional-old-project",Project.builder().id("fictional-old-project").email(A).ownerAccountId(oldId).projectName("Old private project").build());
        appMap.put("fictional-old-app",Application.builder().id("fictional-old-app").email(A).ownerAccountId(oldId).company("Old private company").role("Intern").build());
        // Simulate an account reincarnation with orphaned old rows, not a real erase.
        userMap.remove(A);Session fresh=registerAndLogin(A);assertNotEquals(oldId,userMap.get(A).getId());
        mvc.perform(get("/api/auth/me").session(old.cookie())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/student-profile/"+A).session(fresh.cookie())).andExpect(status().isNotFound());
        mvc.perform(get("/api/resumes/file").session(fresh.cookie())).andExpect(status().isNotFound());
        mvc.perform(post("/api/student-profile").session(fresh.cookie()).header("X-CSRF-TOKEN",fresh.csrf()).contentType("application/json").content(profile(A,"NEW"))).andExpect(status().isConflict());
        mvc.perform(delete("/api/resumes/"+A).session(fresh.cookie()).header("X-CSRF-TOKEN",fresh.csrf())).andExpect(status().isOk());
        assertEquals(oldId,resumeMap.get(A).getOwnerAccountId());assertEquals("OLD-PRIVATE",profileMap.get(A).getStudentId());
        mvc.perform(get("/api/portfolio/me").session(fresh.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/applications/me").session(fresh.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete("/api/applications/fictional-old-app").session(fresh.cookie()).header("X-CSRF-TOKEN",fresh.csrf())).andExpect(status().isNotFound());
        assertTrue(appMap.containsKey("fictional-old-app"));
    }
    @Test void preexistingLegacyProfileRemainsReadableEditableWithoutAdoption() throws Exception {
        User legacy=User.builder().id(UUID.randomUUID().toString()).email(A).fullName("Fictional legacy").password(encoder.encode(PASS)).role("STUDENT").isActive(true).isEmailVerified(true).authVersion(0L).build();userMap.put(A,legacy);
        StudentProfile original=StudentProfile.builder().id(UUID.randomUUID().toString()).email(A).fullName("Legacy").studentId("LEGACY").build();profileMap.put(A,original);
        Session guest=csrf(null);MvcResult login=mvc.perform(post("/api/auth/login").session(guest.cookie()).header("X-CSRF-TOKEN",guest.csrf()).contentType("application/json").content(mapper.writeValueAsString(Map.of("email",A,"password",PASS)))).andExpect(status().isOk()).andReturn();Session signed=csrf((MockHttpSession)login.getRequest().getSession(false));
        mvc.perform(get("/api/student-profile/"+A).session(signed.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.studentId").value("LEGACY"));
        mvc.perform(put("/api/student-profile/"+A).session(signed.cookie()).header("X-CSRF-TOKEN",signed.csrf()).contentType("application/json").content(profile(A,"CORRECTED"))).andExpect(status().isOk()).andExpect(jsonPath("$.ownerAccountId").doesNotExist());
        assertEquals(original.getId(),profileMap.get(A).getId());assertNull(profileMap.get(A).getOwnerAccountId());assertEquals("CORRECTED",profileMap.get(A).getStudentId());
    }
    @Test void realAccountBoundaryAndPrivateFiles() throws Exception {
        mvc.perform(get("/api/student-profile/"+A)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/resumes/file")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/signup").contentType("application/json").content("{}")).andExpect(status().isForbidden());
        Session a=registerAndLogin(A), b=registerAndLogin(B);
        mvc.perform(get("/api/auth/me").session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(A));
        mvc.perform(post("/api/student-profile").session(a.cookie()).contentType("application/json").content(profile(A,"SYNTH-001"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/student-profile").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(profile(A,"SYNTH-001"))).andExpect(status().isOk()).andExpect(jsonPath("$.studentId").value("SYNTH-001")).andExpect(jsonPath("$.hasResume").value(false));
        mvc.perform(post("/api/student-profile").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(profile(B,"SYNTH-002"))).andExpect(status().isOk());
        mvc.perform(get("/api/student-profile/"+A).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.studentId").value("SYNTH-001"));
        mvc.perform(get("/api/student-profile/"+A).session(b.cookie())).andExpect(status().isForbidden());
        mvc.perform(put("/api/student-profile/"+A).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(profile(A,"STOLEN"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/student-profile").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(profile(A,"STOLEN"))).andExpect(status().isForbidden());
        assertEquals("SYNTH-001",profileMap.get(A).getStudentId());
        mvc.perform(get("/api/admin/dashboard").session(a.cookie())).andExpect(status().isForbidden());verifyNoInteractions(admin);
        String app=mapper.writeValueAsString(Map.of("email",A,"company","Fictional Corp","role","Intern","status","APPLIED"));
        MvcResult created=mvc.perform(post("/api/applications").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(app)).andExpect(status().isOk()).andReturn();
        String id=mapper.readTree(created.getResponse().getContentAsString()).get("id").asText();
        mvc.perform(get("/api/applications/"+A).session(b.cookie())).andExpect(status().isForbidden());
        mvc.perform(put("/api/applications/"+id).param("status","OFFER").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf())).andExpect(status().isNotFound());
        mvc.perform(delete("/api/applications/"+id).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf())).andExpect(status().isNotFound());
        mvc.perform(put("/api/applications/"+id).param("status","INTERVIEW").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("INTERVIEW"));
        byte[] pdf;try(PDDocument doc=new PDDocument();ByteArrayOutputStream out=new ByteArrayOutputStream()){doc.addPage(new PDPage());doc.save(out);pdf=out.toByteArray();}
        MockMultipartFile valid=new MockMultipartFile("file","fictional.pdf","application/pdf",pdf);
        MockMultipartFile fake=new MockMultipartFile("file","fake.pdf","application/pdf","not a pdf".getBytes());
        MockMultipartFile tooLarge=new MockMultipartFile("file","big.pdf","application/pdf",new byte[ResumeService.MAX_BYTES+1]);
        mvc.perform(multipart("/api/resumes/upload").file(fake).param("email",A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/resumes/upload").file(tooLarge).param("email",A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/resumes/upload").file(valid).param("email",A).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf())).andExpect(status().isForbidden());
        mvc.perform(multipart("/api/resumes/upload").file(valid).file(valid).param("email",A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/resumes/upload").file(valid).param("email",A,B).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/resumes/upload").file(valid).param("email",A).param("unexpected","fixture").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        verifyNoInteractions(resumePrivacy);
        mvc.perform(multipart("/api/resumes/upload").file(valid).param("email",A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.resumeUrl").value("/api/resumes/file")).andExpect(jsonPath("$.pdfBytes").doesNotExist());
        mvc.perform(get("/api/resumes/file").session(a.cookie())).andExpect(status().isOk()).andExpect(content().bytes(pdf));
        mvc.perform(get("/api/resumes/file").session(b.cookie())).andExpect(status().isNotFound());
        mvc.perform(get("/api/resumes/"+A).session(b.cookie())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/resumes/"+A).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf())).andExpect(status().isForbidden());
        verify(resumePrivacy).clearRetiredArtifacts(A);verify(resumePrivacy,never()).clearRetiredArtifacts(B);
        projectMap.put("p-a",Project.builder().id("p-a").email(A).ownerAccountId(userMap.get(A).getId()).build());
        mvc.perform(get("/api/projects/report/p-a").session(b.cookie())).andExpect(status().isNotFound());verifyNoInteractions(projectService);
        when(refinements.findById("r-a")).thenReturn(Optional.of(ResumeRefinement.builder().id("r-a").email(A).build()));
        mvc.perform(get("/api/resume-refinement/history/version/r-a").session(b.cookie())).andExpect(status().isNotFound());verifyNoInteractions(refinementService);
        mvc.perform(get("/api/interview/history").session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));verify(interviewService,never()).getInterviewHistory(B);
        String search = "{\"role\":\"Java Intern\",\"city\":\"Hyderabad\",\"workMode\":\"Remote\"}";
        mvc.perform(post("/api/jobs/search").session(a.cookie()).contentType("application/json").content(search)).andExpect(status().isForbidden());
        verifyNoInteractions(jobProvider);
        when(jobProvider.searchDetailed(any(), eq(false))).thenReturn(new JSearchJobProvider.SearchResult(List.of(com.careeros.careeros_backend.dto.JobListing.builder().id("jsearch:mock").title("Java Developer").source("JSearch").build()), false, java.time.Instant.now(), java.time.Instant.now().plusSeconds(43200)));
        mvc.perform(post("/api/jobs/search").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(search)).andExpect(status().isOk()).andExpect(jsonPath("$.jobs[0].id").value("jsearch:mock")).andExpect(jsonPath("$.jobs[0].declaredSkillTerms[0]").value("java")).andExpect(jsonPath("$.cacheHit").value(false));
        verify(jobProvider).searchDetailed(argThat(r -> "Java Intern".equals(r.getRole()) && "Hyderabad".equals(r.getCity())), eq(false));
        when(jobProvider.searchDetailed(any(), eq(true))).thenThrow(new JSearchException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS, "Free quota exhausted."));
        mvc.perform(post("/api/internships/search").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(search)).andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.message").value("Free quota exhausted."));
        mvc.perform(get("/api/opportunities/context")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/opportunities/context").session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.configured").value(false)).andExpect(jsonPath("$.declaredSkillCount").value(1)).andExpect(jsonPath("$.roles").isArray());
        profileMap.get(B).setSkills(List.of("Python"));
        mvc.perform(post("/api/jobs/search").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(search)).andExpect(status().isOk()).andExpect(jsonPath("$.jobs[0].declaredSkillTerms").isEmpty());
        mvc.perform(get("/api/internships/recommend/"+A).session(a.cookie())).andExpect(status().isServiceUnavailable());
        mvc.perform(post("/api/resume-pdf/download").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content("{}")).andExpect(status().isServiceUnavailable());
        mvc.perform(post("/api/gemini/ask").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content("{\"prompt\":\"synthetic\"}")).andExpect(status().isServiceUnavailable());verifyNoInteractions(gemini);
        mvc.perform(post("/api/auth/logout").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isNoContent());assertTrue(a.cookie().isInvalid());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test void absoluteAuthenticationAgeExpiresOldMissingAndFutureSessions() throws Exception {
        Session a=registerAndLogin(A);
        assertInstanceOf(Long.class,a.cookie().getAttribute(AuthSessionGuard.ISSUED_AT_ATTRIBUTE));
        mvc.perform(get("/api/auth/me").session(a.cookie())).andExpect(status().isOk());
        a.cookie().setAttribute(AuthSessionGuard.ISSUED_AT_ATTRIBUTE,System.currentTimeMillis()-AuthSessionGuard.MAX_AUTH_AGE_MILLIS-1000);
        mvc.perform(get("/api/auth/me").session(a.cookie())).andExpect(status().isUnauthorized());
        assertTrue(a.cookie().isInvalid());
        Session renewed=loginVerified(A,PASS);
        mvc.perform(get("/api/auth/me").session(renewed.cookie())).andExpect(status().isOk());
        renewed.cookie().removeAttribute(AuthSessionGuard.ISSUED_AT_ATTRIBUTE);
        mvc.perform(get("/api/auth/me").session(renewed.cookie())).andExpect(status().isUnauthorized());
        assertTrue(renewed.cookie().isInvalid());
        Session future=loginVerified(A,PASS);
        future.cookie().setAttribute(AuthSessionGuard.ISSUED_AT_ATTRIBUTE,System.currentTimeMillis()+60000);
        mvc.perform(get("/api/auth/me").session(future.cookie())).andExpect(status().isUnauthorized());
        assertTrue(future.cookie().isInvalid());
    }

    @Test void unreviewedEmployerScoresAreDeniedAndMalformedInputIs400() throws Exception {
        Session a=registerAndLogin(A);
        mvc.perform(get("/api/career/company-readiness/"+A).session(a.cookie())).andExpect(status().isServiceUnavailable());
        mvc.perform(get("/api/internship/"+A).session(a.cookie())).andExpect(status().isServiceUnavailable());
        verifyNoInteractions(companyReadiness,internshipReadiness);
        mvc.perform(post("/api/student-profile").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content("{\"malformed\":")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Invalid or incomplete request. Check the submitted fields."));
        assertFalse(profileMap.containsKey(A));
    }

    @Test void localSkillGapIsAuthenticatedAndAccountScoped() throws Exception {
        mvc.perform(get("/api/career/skill-gap/me")).andExpect(status().isUnauthorized());
        Session a=registerAndLogin(A), b=registerAndLogin(B);
        seedProfile(A, StudentProfile.builder().email(A).dreamRole("AI/ML Engineer").skills(List.of("Python","SQL","JavaScript","Machine learning")).studentId("FAKE-A").build());
        seedProfile(B, StudentProfile.builder().email(B).dreamRole("Backend Developer").skills(List.of("Java","SQL","Git","REST API","DSA","Testing","MySQL","Docker")).studentId("FAKE-B").build());
        mvc.perform(get("/api/career/skill-gap/me").session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.targetRole").value("AI/ML Engineer")).andExpect(jsonPath("$.skillMatchPercentage").value(32)).andExpect(jsonPath("$.resumeConsidered").value(false)).andExpect(jsonPath("$.saved").value(false)).andExpect(jsonPath("$.studentId").doesNotExist()).andExpect(jsonPath("$.email").doesNotExist());
        mvc.perform(get("/api/career/skill-gap/me").session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.targetRole").value("Backend Engineer")).andExpect(jsonPath("$.skillMatchPercentage").value(79));
        mvc.perform(get("/api/career/skill-gap/"+A).session(b.cookie())).andExpect(status().isForbidden());
        mvc.perform(post("/api/career/skill-gap/me").session(a.cookie())).andExpect(status().isForbidden());
        mvc.perform(post("/api/career/skill-gap/me").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content("{\"email\":\""+B+"\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.saved").value(true));
        assertTrue(skillGapMap.containsKey(A));assertFalse(skillGapMap.containsKey(B));
        mvc.perform(get("/api/career/skill-gap/me").session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.saved").value(false));
        profileMap.get(B).setDreamRole("Unreviewed role");
        mvc.perform(post("/api/career/skill-gap/me").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.analysisStatus").value("UNSUPPORTED_ROLE")).andExpect(jsonPath("$.skillMatchPercentage").doesNotExist());
        assertFalse(skillGapMap.containsKey(B)); verifyNoInteractions(gemini,jobProvider);
    }

    @Test void localRoadmapTracksOnlyOwnCurrentMilestones() throws Exception {
        String endpoint="/api/roadmap/me";
        mvc.perform(get(endpoint)).andExpect(status().isUnauthorized());
        Session a=registerAndLogin(A), b=registerAndLogin(B);
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PROFILE_REQUIRED"));
        seedProfile(A,StudentProfile.builder().email(A).dreamRole("AI/ML Engineer").skills(List.of("Python","SQL")).build());
        seedProfile(B,StudentProfile.builder().email(B).dreamRole("AI/ML Engineer").skills(List.of("Python","SQL")).build());
        var result=mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("READY")).andExpect(jsonPath("$.completedCount").value(0)).andExpect(jsonPath("$.milestones[0].category").value("foundation")).andExpect(jsonPath("$.email").doesNotExist()).andReturn();
        JsonNode plan=mapper.readTree(result.getResponse().getContentAsString());
        String token=plan.get("planToken").asText(), milestone=plan.get("milestones").get(0).get("id").asText();
        String check=mapper.writeValueAsString(Map.of("planToken",token,"milestoneId",milestone,"completed",true,"email",B));
        mvc.perform(post(endpoint+"/progress").session(a.cookie()).contentType("application/json").content(check)).andExpect(status().isForbidden());
        mvc.perform(post(endpoint+"/progress").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(check)).andExpect(status().isOk()).andExpect(jsonPath("$.completedCount").value(1));
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.milestones[0].completed").value(true));
        var bPlan=mapper.readTree(mvc.perform(get(endpoint).session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.completedCount").value(0)).andReturn().getResponse().getContentAsString());
        String bToken=bPlan.get("planToken").asText(), bMilestone=bPlan.get("milestones").get(0).get("id").asText();
        assertNotEquals(token,bToken);
        mvc.perform(post(endpoint+"/progress").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(check)).andExpect(status().isConflict());
        String bCheck=mapper.writeValueAsString(Map.of("planToken",bToken,"milestoneId",bMilestone,"completed",true));
        mvc.perform(post(endpoint+"/progress").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(bCheck)).andExpect(status().isOk()).andExpect(jsonPath("$.completedCount").value(1));
        assertEquals(2,roadmapMap.size());
        String uncheck=mapper.writeValueAsString(Map.of("planToken",bToken,"milestoneId",bMilestone,"completed",false));
        mvc.perform(post(endpoint+"/progress").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(uncheck)).andExpect(status().isOk()).andExpect(jsonPath("$.completedCount").value(0));
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.completedCount").value(1));
        String invalid=mapper.writeValueAsString(Map.of("planToken",token,"milestoneId","invalid","completed",true));
        mvc.perform(post(endpoint+"/progress").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(invalid)).andExpect(status().isBadRequest());
        String learned=plan.get("milestones").get(0).get("title").asText().substring("Practice ".length());
        profileMap.get(A).setSkills(List.of("Python","SQL",learned));
        mvc.perform(post(endpoint+"/progress").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(check)).andExpect(status().isConflict());
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.completedCount").value(0));
        profileMap.get(A).setDreamRole("Backend Developer");
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.targetRole").value("Backend Engineer")).andExpect(jsonPath("$.completedCount").value(0));
        profileMap.get(A).setDreamRole("Unreviewed role");
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UNSUPPORTED_ROLE")).andExpect(jsonPath("$.completionPercentage").doesNotExist());
        verifyNoInteractions(gemini,jobProvider);
    }

    private byte[] textPdf(String... lines) throws Exception {return multiPagePdf(lines);}
    private byte[] multiPagePdf(String[]... pages) throws Exception {
        try(PDDocument doc=new PDDocument();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            for(String[] lines:pages){
                PDPage page=new PDPage();doc.addPage(page);
                if(lines.length==0)continue;
                try(var stream=new org.apache.pdfbox.pdmodel.PDPageContentStream(doc,page)){
                    stream.beginText();
                    stream.setFont(new org.apache.pdfbox.pdmodel.font.PDType1Font(org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA),12);
                    stream.newLineAtOffset(50,740);
                    for(String line:lines){stream.showText(line);stream.newLineAtOffset(0,-20);}
                    stream.endText();
                }
            }
            doc.save(out);return out.toByteArray();
        }
    }
    @Test void localResumeReviewUsesCurrentOwnPdfAndProfile() throws Exception {
        String endpoint="/api/resume-analysis/me";
        mvc.perform(get(endpoint)).andExpect(status().isUnauthorized());
        Session a=registerAndLogin(A), b=registerAndLogin(B);
        seedProfile(A,StudentProfile.builder().email(A).dreamRole("AI/ML Engineer").skills(List.of("Python","SQL","Java")).currentYear("3rd Year").build());
        seedProfile(B,StudentProfile.builder().email(B).dreamRole("Backend Developer").skills(List.of("Java")).build());
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RESUME_REQUIRED")).andExpect(jsonPath("$.reviewScore").doesNotExist());
        MockMultipartFile pdf=new MockMultipartFile("file","synthetic.pdf","application/pdf",multiPagePdf(new String[]{"Fictional Student", "fake@example.test","Education","Technical Skills","Python, SQL, JavaScript","Projects","Built a small test project"},new String[0]));
        mvc.perform(multipart("/api/resumes/upload").file(pdf).param("email",A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk());
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("READY")).andExpect(jsonPath("$.reviewScore").value(100)).andExpect(jsonPath("$.profileCoverage").value(67)).andExpect(jsonPath("$.roleCoverage").value(17)).andExpect(jsonPath("$.academicStage").value("3rd Year")).andExpect(jsonPath("$.profileNotFound[0]").value("Java")).andExpect(jsonPath("$.email").doesNotExist()).andExpect(jsonPath("$.resumeText").doesNotExist())
            .andExpect(jsonPath("$.catalogEvidence.version").value("literal-skills-v1")).andExpect(jsonPath("$.catalogEvidence.coverage").value("PARTIAL"))
            .andExpect(jsonPath("$.documentEvidence.hasPdf").value(true)).andExpect(jsonPath("$.documentEvidence.pageCount").value(2))
            .andExpect(jsonPath("$.documentEvidence.pagesWithUsableText").value(1)).andExpect(jsonPath("$.documentEvidence.actionLineCount").value(1));
        assertEquals(2,resumeMap.get(A).getPageCount());assertEquals(1,resumeMap.get(A).getPagesWithUsableText());
        var selected=mvc.perform(get(endpoint).param("targetRole","Backend Engineer").session(a.cookie())).andExpect(status().isOk())
            .andExpect(header().string("Cache-Control","no-store")).andExpect(jsonPath("$.targetRole").value("Backend Engineer")).andReturn();
        assertFalse(selected.getResponse().getContentAsString().contains("fake@example.test"));
        assertEquals("AI/ML Engineer",profileMap.get(A).getDreamRole());
        mvc.perform(get(endpoint).param("targetRole","Not a reviewed role").session(a.cookie())).andExpect(status().isBadRequest());
        mvc.perform(post(endpoint).param("targetRole","").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk())
            .andExpect(jsonPath("$.targetRole").value("")).andExpect(jsonPath("$.roleCoverage").doesNotExist());
        // Legacy PDF still downloads and reviews without inventing page metadata or timestamps.
        resumeMap.get(A).setPageCount(null);resumeMap.get(A).setPagesWithUsableText(null);resumeMap.get(A).setUploadedAt(null);
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.documentEvidence.hasPdf").value(true))
            .andExpect(jsonPath("$.documentEvidence.pageCount").doesNotExist()).andExpect(jsonPath("$.documentEvidence.pagesWithUsableText").doesNotExist());
        mvc.perform(get("/api/resumes/file").session(a.cookie())).andExpect(status().isOk()).andExpect(content().bytes(pdf.getBytes()));
        var badPdf=new MockMultipartFile("file","bad.pdf","application/pdf","%PDF-invalid".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        mvc.perform(multipart("/api/resumes/upload").file(badPdf).param("email",A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        String[][] pages=new String[11][0];
        var tooManyPages=new MockMultipartFile("file","long.pdf","application/pdf",multiPagePdf(pages));
        mvc.perform(multipart("/api/resumes/upload").file(tooManyPages).param("email",A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        mvc.perform(get("/api/resumes/file").session(a.cookie())).andExpect(status().isOk()).andExpect(content().bytes(pdf.getBytes()));
        mvc.perform(get(endpoint).session(b.cookie()).param("email",A)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RESUME_REQUIRED"));
        mvc.perform(post(endpoint).session(a.cookie())).andExpect(status().isForbidden());
        mvc.perform(post(endpoint).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(mapper.writeValueAsString(Map.of("email",A)))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RESUME_REQUIRED"));
        profileMap.get(A).setDreamRole("Backend Developer");profileMap.get(A).setSkills(List.of("Java","JavaScript"));
        mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.profileCoverage").value(50)).andExpect(jsonPath("$.targetRole").value("Backend Engineer"));
        MockMultipartFile replacement=new MockMultipartFile("file","new.pdf","application/pdf",textPdf("Java"));
        mvc.perform(multipart("/api/resumes/upload").file(replacement).param("email",A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk());
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.reviewScore").value(0)).andExpect(jsonPath("$.profileMentions[0]").value("Java")).andExpect(jsonPath("$.profileNotFound[0]").value("JavaScript"))
            .andExpect(jsonPath("$.documentEvidence.pageCount").value(1)).andExpect(jsonPath("$.documentEvidence.pagesWithUsableText").value(1));
        MockMultipartFile empty=new MockMultipartFile("file","no-text.pdf","application/pdf",textPdf());
        mvc.perform(multipart("/api/resumes/upload").file(empty).param("email",A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk());
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("TEXT_UNAVAILABLE")).andExpect(jsonPath("$.reviewScore").doesNotExist())
            .andExpect(jsonPath("$.documentEvidence.hasPdf").value(true)).andExpect(jsonPath("$.documentEvidence.pageCount").value(1))
            .andExpect(jsonPath("$.documentEvidence.pagesWithUsableText").value(0)).andExpect(jsonPath("$.documentEvidence.actionLineCount").doesNotExist())
            .andExpect(jsonPath("$.documentEvidence.checks[0].status").value("NOT_DETECTED")).andExpect(jsonPath("$.documentEvidence.checks[1].status").value("NOT_ASSESSED"));
        mvc.perform(delete("/api/resumes/"+A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk());
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RESUME_REQUIRED"));
        mvc.perform(delete("/api/resumes/"+A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk());
        verify(resumePrivacy,times(5)).clearRetiredArtifacts(A);verify(resumePrivacy,never()).clearRetiredArtifacts(B);
        verify(resumePrivacy,times(2)).syncProfileFlags(A,false);
        verifyNoInteractions(gemini,jobProvider);
    }

    @Test void editableResumeDraftRequiresOwnSessionCsrfAndStrictNestedJson()throws Exception{
        String endpoint="/api/resume-builder/draft";
        mvc.perform(get(endpoint)).andExpect(status().isUnauthorized());
        Session a=registerAndLogin(A);
        when(resumeBuilder.get(A)).thenReturn(new ResumeBuilderDraft.Envelope(null,0,null,null));
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
            .andExpect(jsonPath("$.revision").value(0)).andExpect(jsonPath("$.draft").doesNotExist());
        String draft="{\"title\":\"Fictional draft\",\"template\":\"MODERN\",\"purpose\":\"GENERAL\",\"targetRole\":\"\",\"contact\":{\"name\":\"\",\"email\":\"\",\"phone\":\"\",\"location\":\"\",\"links\":[]},\"summary\":\"\",\"sections\":[]}";
        String save="{\"draftId\":null,\"revision\":0,\"draft\":"+draft+"}";
        mvc.perform(put(endpoint).session(a.cookie()).contentType("application/json").content(save)).andExpect(status().isForbidden());
        for(String invalid:List.of(save.replace("\"revision\":0","\"revision\":\"0\""),
            save.replace("\"links\":[]","\"links\":[{\"label\":\"x\",\"url\":42}]"),
            save.replace("\"summary\":\"\"","\"summary\":\"\",\"jobDescription\":\"private\""),
            save.replace("\"title\":\"Fictional draft\"","\"title\":\"x\",\"title\":\"y\""))){
            mvc.perform(put(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(invalid)).andExpect(status().isBadRequest());
        }
        verify(resumeBuilder,never()).save(anyString(),any());
        String id=UUID.randomUUID().toString();
        when(resumeBuilder.save(eq(A),any())).thenAnswer(i->{ResumeBuilderDraft.SaveRequest r=i.getArgument(1);return new ResumeBuilderDraft.Envelope(id,1,r.draft(),java.time.Instant.now());});
        mvc.perform(put(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(save))
            .andExpect(status().isOk()).andExpect(jsonPath("$.draftId").value(id)).andExpect(jsonPath("$.revision").value(1));
        mvc.perform(delete(endpoint).param("draftId",id).param("revision","1").session(a.cookie())).andExpect(status().isForbidden());
        mvc.perform(delete(endpoint).param("draftId",id).param("revision","1").param("email",B).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        mvc.perform(delete(endpoint).param("draftId",id).param("revision","1").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isNoContent());
        verify(resumeBuilder).delete(A,id,1L);
    }
    @Test void firstPrimaryUploadDoesNotOverwriteAnExistingPrivatePdf()throws Exception{
        Session a=registerAndLogin(A);
        byte[] archived=textPdf("Fictional already archived");
        when(mongo.find(any(org.springframework.data.mongodb.core.query.Query.class),eq(ResumePortfolioRecord.class))).thenReturn(List.of(
            ResumePortfolioRecord.builder().email(A).ownerAccountId(userMap.get(A).getId()).pdfBytes(archived.clone()).build()));
        mvc.perform(multipart("/api/resumes/upload").file(new MockMultipartFile("file","Archived.pdf","application/pdf",archived.clone()))
            .param("email",A).param("initialOnly","true").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isConflict());
        assertFalse(resumeMap.containsKey(A));verify(resumePrivacy,never()).clearRetiredArtifacts(A);
        byte[] original=textPdf("Fictional initial primary");
        var file=new MockMultipartFile("file","C:\\private-path\\First Resume.pdf","application/pdf",original.clone());
        mvc.perform(multipart("/api/resumes/upload").file(file).param("email",A).param("initialOnly","true").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.resumeFileName").value("First Resume.pdf"));
        mvc.perform(get("/api/resume-analysis/me").session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.fileName").value("First Resume.pdf"));
        var second=new MockMultipartFile("file","Second.pdf","application/pdf",textPdf("Different fictional file"));
        mvc.perform(multipart("/api/resumes/upload").file(second).param("email",A).param("initialOnly","true").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isConflict());
        mvc.perform(multipart("/api/resumes/upload").file(second).param("email",A).param("initialOnly","maybe").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        assertArrayEquals(original,resumeMap.get(A).getPdfBytes());verify(resumePrivacy,times(1)).clearRetiredArtifacts(A);
        // Legacy path remains available only as an explicitly requested replacement.
        mvc.perform(multipart("/api/resumes/upload").file(second).param("email",A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk());
        mvc.perform(get("/api/resume-analysis/me").session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.fileName").value("Second.pdf"));
    }
    @Test void additionalResumeRoutesRequireSessionCsrfAndStrictMultipartShape()throws Exception{
        mvc.perform(get("/api/resume-portfolio")).andExpect(status().isUnauthorized());
        Session a=registerAndLogin(A);
        when(portfolio.list(A)).thenReturn(List.of());
        mvc.perform(get("/api/resume-portfolio").session(a.cookie())).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andExpect(jsonPath("$.length()").value(0));
        String id=UUID.randomUUID().toString();
        var file=new MockMultipartFile("file","fictional.pdf","application/pdf",new byte[]{1,2});
        mvc.perform(multipart("/api/resume-portfolio").file(file).param("label","Version").param("operationId",id).session(a.cookie())).andExpect(status().isForbidden());
        mvc.perform(multipart("/api/resume-portfolio").file(file).param("label","Version").param("operationId",id).param("email",B).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        verify(portfolio,never()).create(anyString(),any(),anyString(),anyString());
        when(portfolio.create(eq(A),any(),eq("Version"),eq(id))).thenReturn(new ResumePortfolioService.Metadata(id,"Version",null,1,1,true));
        mvc.perform(multipart("/api/resume-portfolio").file(file).param("label","Version").param("operationId",id).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.recordId").value(id));
        mvc.perform(delete("/api/resume-portfolio/"+id).session(a.cookie())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/resume-portfolio/"+id).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isNoContent());
        verify(portfolio).delete(A,id);
    }
    @Test void temporaryResumePreviewUsesOnlyExplicitInputsAndNeverMutatesOwnRecords()throws Exception{
        String account="preview-a@example.test", other="preview-b@example.test", endpoint="/api/resume-analysis/preview";
        Session a=registerAndLogin(account),b=registerAndLogin(other);
        seedProfile(account,StudentProfile.builder().email(account).fullName("Mira Sen").dreamRole("Backend Developer").currentYear("4th Year").skills(List.of("PRIVATE_PROFILE_SKILL")).build());
        seedProfile(other,StudentProfile.builder().email(other).fullName("Jordan Wells").build());
        byte[] original=textPdf("Mira Sen","Stored synthetic document");
        mvc.perform(multipart("/api/resumes/upload").file(new MockMultipartFile("file","stored.pdf","application/pdf",original.clone())).param("email",account).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk());
        byte[] fixture=textPdf("MIRA SEN","fake@example.test | 9876543210 | github.com/fictional/project","EDUCATION",
            "B.Tech CSE | Expected graduation 2028 | Example College | CGPA 8.5","TECHNICAL SKILLS","Languages: Python, JavaScript, SQL",
            "PROJECTS","Fictional Study Tracker","Built a synthetic API and tested 4 endpoints","Developed a team dashboard",
            "HACKATHONS & COMPETITIONS","Fictional Study Tracker","CERTIFICATIONS","Python Certification","AWS Certification",
            "EXTRACURRICULAR ACTIVITIES","Organized a college event","ADDITIONAL INFORMATION","Coursework: Statistics, DSA");
        clearInvocations(profiles,resumes,resumePrivacy,mongo);
        mvc.perform(multipart(endpoint).file(new MockMultipartFile("file","temporary.pdf","application/pdf",fixture.clone())).session(a.cookie())).andExpect(status().isForbidden());
        var general=mvc.perform(multipart(endpoint).file(new MockMultipartFile("file","temporary.pdf","application/pdf",fixture.clone()))
            .param("targetRole","AI Engineer").param("academicStage","2nd Year").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
            .andExpect(jsonPath("$.nameCue").value("NOT_REQUESTED")).andExpect(jsonPath("$.review.status").value("READY"))
            .andExpect(jsonPath("$.review.targetRole").value("AI/ML Engineer")).andExpect(jsonPath("$.review.academicStage").value("2nd Year"))
            .andExpect(jsonPath("$.review.uploadedAt").doesNotExist()).andExpect(jsonPath("$.review.fileName").doesNotExist()).andExpect(jsonPath("$.review.profileCoverage").doesNotExist())
            .andExpect(jsonPath("$.review.profileMentions").isEmpty()).andExpect(jsonPath("$.review.documentEvidence.pageCount").value(1))
            .andExpect(jsonPath("$.review.documentEvidence.actionLineCount").value(3))
            .andExpect(jsonPath("$.review.documentEvidence.possibleResultLineCount").value(1)).andReturn();
        String body=general.getResponse().getContentAsString();
        var literal=mapper.readTree(body).path("review").path("catalogEvidence");
        assertEquals("literal-skills-v1",literal.path("version").asText());assertEquals("COMPLETE",literal.path("coverage").asText());
        var terms=new java.util.HashMap<String,String>();
        literal.path("terms").forEach(node->terms.put(node.path("label").asText(),node.path("status").asText()));
        assertEquals("OBSERVED",terms.get("Python"));assertEquals("OBSERVED",terms.get("JavaScript"));
        assertEquals("NOT_DETECTED",terms.get("Java"));assertEquals("NOT_DETECTED",terms.get("MySQL"));
        for(String secret:List.of("PRIVATE_PROFILE_SKILL","MIRA SEN","fake@example.test","9876543210","fictional/project","Fictional Study Tracker"))assertFalse(body.contains(secret));
        var evidence=mapper.readTree(body).path("review").path("documentEvidence").path("checks");
        for(String id:List.of("education","degree","institution","education_dates","academic_results","graduation","skills","projects","competitions","certifications","activities","coursework"))
            assertTrue(java.util.stream.StreamSupport.stream(evidence.spliterator(),false).anyMatch(node->node.path("id").asText().equals(id)&&node.path("status").asText().equals("OBSERVED")),id);
        verifyNoInteractions(profiles,resumes,resumePrivacy,mongo);
        mvc.perform(multipart(endpoint).file(new MockMultipartFile("file","temporary.pdf","application/pdf",fixture.clone()))
            .param("checkProfileName","true").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.nameCue").value("LIKELY_MATCH"))
            .andExpect(jsonPath("$.review.targetRole").value("")).andExpect(jsonPath("$.review.academicStage").value("Unknown"))
            .andExpect(jsonPath("$.review.profileMentions").isEmpty());
        verify(profiles).findNameForOwner(account,userMap.get(account).getId());
        verify(profiles,never()).findByEmailAndOwnerAccountId(anyString(),nullable(String.class));
        mvc.perform(multipart(endpoint).file(new MockMultipartFile("file","temporary.pdf","application/pdf",fixture.clone()))
            .param("checkProfileName","true").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.nameCue").value("NO_MATCH"));
        byte[] secondPage=multiPagePdf(new String[]{},new String[]{"Mira Sen","Education"});
        mvc.perform(multipart(endpoint).file(new MockMultipartFile("file","temporary.pdf","application/pdf",secondPage))
            .param("checkProfileName","true").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.nameCue").value("UNCERTAIN"));
        mvc.perform(multipart(endpoint).file(new MockMultipartFile("file","scan.pdf","application/pdf",textPdf()))
            .param("checkProfileName","true").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.nameCue").value("UNCERTAIN")).andExpect(jsonPath("$.review.status").value("TEXT_UNAVAILABLE"));
        mvc.perform(multipart(endpoint).file(new MockMultipartFile("file","bad.pdf","application/pdf","%PDF-invalid".getBytes(java.nio.charset.StandardCharsets.US_ASCII)))
            .session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        mvc.perform(multipart(endpoint).file(new MockMultipartFile("file","long.pdf","application/pdf",multiPagePdf(new String[11][0])))
            .session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        mvc.perform(multipart(endpoint).file(new MockMultipartFile("file","temporary.pdf","application/pdf",fixture.clone()))
            .param("checkProfileName","maybe").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        mvc.perform(multipart(endpoint).file(new MockMultipartFile("file","temporary.pdf","application/pdf",fixture.clone()))
            .param("targetRole","Backend Engineer","Frontend Engineer").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        mvc.perform(multipart(endpoint).file(new MockMultipartFile("file","temporary.pdf","application/pdf",fixture.clone()))
            .file(new MockMultipartFile("file","second.pdf","application/pdf",fixture.clone())).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        mvc.perform(multipart(endpoint).file(new MockMultipartFile("file","temporary.pdf","application/pdf",fixture.clone()))
            .param("email",other).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        verifyNoInteractions(resumes,resumePrivacy,mongo);
        assertArrayEquals(original,resumeMap.get(account).getPdfBytes());assertEquals("Backend Developer",profileMap.get(account).getDreamRole());
        assertFalse(resumeMap.containsKey(other));
    }

    @Test void editablePdfSourceRequiresAuthenticationAndCsrfAndDoesNotPersist()throws Exception{
        var a=registerAndLogin("editable-a@example.test");var b=registerAndLogin("editable-b@example.test");
        String endpoint="/api/resume-analysis/preview/editable";
        byte[] data=textPdf("Fictional external candidate","Education","Actual Python coursework");
        mvc.perform(multipart(endpoint).file(new MockMultipartFile("file","test.pdf","application/pdf",data.clone())).session(a.cookie())).andExpect(status().isForbidden());
        clearInvocations(resumes,profiles,mongo,resumePrivacy,portfolio);
        mvc.perform(multipart(endpoint).file(new MockMultipartFile("file","test.pdf","application/pdf",data.clone())).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andExpect(jsonPath("$.status").value("READY")).andExpect(jsonPath("$.text").value(org.hamcrest.Matchers.containsString("Actual Python coursework")));
        verifyNoInteractions(resumes,profiles,mongo,resumePrivacy,portfolio);
        mvc.perform(multipart(endpoint).file(new MockMultipartFile("file","test.pdf","application/pdf",data.clone())).param("email","editable-b@example.test").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isBadRequest());
        var source="/api/resume-analysis/preview/editable-saved";
        var stored=mvc.perform(multipart("/api/resumes/upload").file(new MockMultipartFile("file","mine.pdf","application/pdf",data.clone())).param("email","editable-a@example.test").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk()).andReturn();
        String revision=mapper.readTree(stored.getResponse().getContentAsString()).path("uploadedAt").asText();
        mvc.perform(post(source).param("recordId","primary").param("revision",revision).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.text").value(org.hamcrest.Matchers.containsString("Actual Python coursework")));
        mvc.perform(post(source).param("recordId","primary").param("revision","2020-01-01T00:00:00").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isConflict());
        mvc.perform(post(source).param("recordId","primary").param("revision",revision).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf())).andExpect(status().isNotFound());
        assertArrayEquals(data,resumeMap.get("editable-a@example.test").getPdfBytes());
    }

    @Test void learningResourcesFollowOwnRoadmapAndKeepLegacyYoutubeLocked() throws Exception {
        // Use fresh synthetic principals instead of consuming the shared real rate limiter's
        // eight-attempt window for the accounts in the four preceding scenarios.
        String A="learning-a@example.test", B="learning-b@example.test";
        String endpoint="/api/resources/me";
        mvc.perform(get(endpoint)).andExpect(status().isUnauthorized());
        Session a=registerAndLogin(A), b=registerAndLogin(B);
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PROFILE_REQUIRED")).andExpect(jsonPath("$.cards[0].topic").value("Git"));
        seedProfile(A,StudentProfile.builder().email(A).dreamRole("AI/ML Engineer").skills(List.of("Python","SQL","private student name")).build());
        seedProfile(B,StudentProfile.builder().email(B).dreamRole("Backend Developer").skills(List.of("Java")).build());
        MvcResult r=mvc.perform(get(endpoint).session(a.cookie()).param("email",B)).andExpect(status().isOk())
            .andExpect(header().string("Cache-Control","no-store")).andExpect(jsonPath("$.targetRole").value("AI/ML Engineer"))
            .andExpect(jsonPath("$.cards[0].topic").value("Git")).andExpect(jsonPath("$.cards[0].state").value("NEXT"))
            .andExpect(jsonPath("$.cards[0].documentation[0].url").value("https://git-scm.com/book/en/v2"))
            .andExpect(jsonPath("$.cards[0].youtubeSearchUrl").value("https://www.youtube.com/results?search_query=Git+beginner+practical+tutorial")).andReturn();
        String json=r.getResponse().getContentAsString();
        assertFalse(json.contains("private student name"));assertFalse(json.contains(A));assertFalse(json.contains(B));
        mvc.perform(get(endpoint).session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.targetRole").value("Backend Engineer"));
        mvc.perform(get("/api/resources/"+A).session(b.cookie())).andExpect(status().isForbidden());
        JsonNode plan=mapper.readTree(mvc.perform(get("/api/roadmap/me").session(a.cookie())).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String token=plan.get("planToken").asText(), id=plan.get("milestones").get(0).get("id").asText();
        String check=mapper.writeValueAsString(Map.of("planToken",token,"milestoneId",id,"completed",true));
        mvc.perform(post("/api/roadmap/me/progress").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(check)).andExpect(status().isOk());
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk())
            .andExpect(jsonPath("$.cards[0].topic").value("Statistics")).andExpect(jsonPath("$.cards[0].state").value("NEXT"));
        profileMap.get(A).setSkills(List.of("Python","SQL","Git"));
        MvcResult learned=mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andReturn();
        assertTrue(learned.getResponse().getContentAsString().contains("Review Git"));
        mvc.perform(get("/api/youtube").param("skill","Git").session(a.cookie())).andExpect(status().isServiceUnavailable());
        verifyNoInteractions(youtubeService,gemini,jobProvider);
    }

    @Test void helpFeedbackPrivateCasCsrfAndLogLifecycle()throws Exception{
        Session a=registerAndLogin(A),b=registerAndLogin(B);String path="/api/help-feedback/me",id="a1234567-1234-4234-8234-123456789abc";
        var rows=new HashMap<String,HelpFeedbackRecord>();
        when(mongo.findOne(any(org.springframework.data.mongodb.core.query.Query.class),eq(HelpFeedbackRecord.class))).thenAnswer(i->matching(rows,i.getArgument(0)));
        when(mongo.insert(any(HelpFeedbackRecord.class))).thenAnswer(i->{HelpFeedbackRecord row=i.getArgument(0);rows.put(row.getId(),row);return row;});
        when(mongo.findAndModify(any(org.springframework.data.mongodb.core.query.Query.class),any(org.springframework.data.mongodb.core.query.Update.class),any(org.springframework.data.mongodb.core.FindAndModifyOptions.class),eq(HelpFeedbackRecord.class))).thenAnswer(i->{
            HelpFeedbackRecord old=matching(rows,i.getArgument(0));if(old==null)return null;
            var set=(org.bson.Document)i.<org.springframework.data.mongodb.core.query.Update>getArgument(1).getUpdateObject().get("$set");
            var next=HelpFeedbackRecord.builder().id(old.getId()).email(old.getEmail()).ownerAccountId(old.getOwnerAccountId()).revision((Long)set.get("revision")).entriesJson((String)set.get("entriesJson")).build();rows.put(next.getId(),next);return next;
        });
        String payload=mapper.writeValueAsString(new HelpFeedbackData.CreateRequest(0L,id,"BUG","HOME","Fictional issue","Fictional detail","","","",null,null,"",true));
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(post(path).session(a.cookie()).contentType("application/json").content(payload)).andExpect(status().isForbidden());
        mvc.perform(post(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload.substring(0,payload.length()-1)+",\"operator\":true}")).andExpect(status().isBadRequest());
        mvc.perform(post(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload)).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(1)).andExpect(jsonPath("$.entries[0].status").value("OPEN")).andExpect(jsonPath("$.entries[0].technicalMetadata.version").value("help-log-v1")).andExpect(jsonPath("$.ownerAccountId").doesNotExist());
        mvc.perform(post(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload)).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(1));
        mvc.perform(get(path).session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.entries.length()").value(0));
        mvc.perform(delete(path+"/"+id).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).param("expectedRevision","0")).andExpect(status().isNotFound());
        String edit=mapper.writeValueAsString(new HelpFeedbackData.EditRequest(1L,true,"Fictional follow-up"));
        mvc.perform(put(path+"/"+id).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(edit)).andExpect(status().isOk()).andExpect(jsonPath("$.entries[0].status").value("CLOSED"));
        mvc.perform(put(path+"/"+id).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(edit)).andExpect(status().isConflict());
        mvc.perform(delete(path+"/"+id).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).param("expectedRevision","2")).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(3)).andExpect(jsonPath("$.entries.length()").value(0));
        verifyNoInteractions(centralAiProvider,centralAiQuota,centralAiIntegrity);
    }

    @Test void notificationPreferencesPrivateCasAndCsrf()throws Exception{
        Session a=registerAndLogin(A),b=registerAndLogin(B);String path="/api/notifications/me";
        var rows=new HashMap<String,NotificationStateRecord>();
        when(mongo.findOne(any(org.springframework.data.mongodb.core.query.Query.class),eq(NotificationStateRecord.class))).thenAnswer(i->matching(rows,i.getArgument(0)));
        when(mongo.insert(any(NotificationStateRecord.class))).thenAnswer(i->{NotificationStateRecord row=i.getArgument(0);rows.put(row.getId(),row);return row;});
        var prefs=new NotificationData.Preferences(false,false,false,false,false,7,"Asia/Kolkata");
        String payload=mapper.writeValueAsString(new NotificationData.Mutation(0L,"SET_PREFERENCES",List.of(),prefs));
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(put(path).session(a.cookie()).contentType("application/json").content(payload)).andExpect(status().isForbidden());
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload.substring(0,payload.length()-1)+",\"ownerAccountId\":\"forged\"}")).andExpect(status().isBadRequest());
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload)).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(1)).andExpect(jsonPath("$.preferences.leadDays").value(7)).andExpect(jsonPath("$.ownerAccountId").doesNotExist());
        mvc.perform(get(path).session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(0)).andExpect(jsonPath("$.preferences.leadDays").value(3));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload)).andExpect(status().isConflict());
        verifyNoInteractions(centralAiProvider,centralAiQuota,centralAiIntegrity);
    }

    @Test void professionalRecordsPrivateCasAndDeletionFence()throws Exception{
        Session a=registerAndLogin(A),b=registerAndLogin(B);String path="/api/professional-records/me";
        var rows=new HashMap<String,ProfessionalRecordsRecord>();
        when(mongo.findOne(any(org.springframework.data.mongodb.core.query.Query.class),eq(ProfessionalRecordsRecord.class))).thenAnswer(i->matching(rows,i.getArgument(0)));
        when(mongo.insert(any(ProfessionalRecordsRecord.class))).thenAnswer(i->{ProfessionalRecordsRecord row=i.getArgument(0);rows.put(row.getId(),row);return row;});
        when(mongo.findAndModify(any(org.springframework.data.mongodb.core.query.Query.class),any(org.springframework.data.mongodb.core.query.Update.class),any(org.springframework.data.mongodb.core.FindAndModifyOptions.class),eq(ProfessionalRecordsRecord.class))).thenAnswer(i->{
            ProfessionalRecordsRecord old=matching(rows,i.getArgument(0));if(old==null)return null;
            var set=(org.bson.Document)i.<org.springframework.data.mongodb.core.query.Update>getArgument(1).getUpdateObject().get("$set");
            var next=ProfessionalRecordsRecord.builder().id(old.getId()).email(old.getEmail()).ownerAccountId(old.getOwnerAccountId()).revision((Long)set.get("revision")).entries((List<ProfessionalRecordsData.Entry>)set.get("entries")).build();rows.put(next.getId(),next);return next;
        });
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(0)).andExpect(jsonPath("$.entries.length()").value(0));
        var entry=new ProfessionalRecordsData.Entry("a1234567-1234-4234-8234-123456789abc","Fictional certificate","CERTIFICATE","Fictional institution","2025-01-01",null,"",null,List.of("SQL"),"");
        String payload=mapper.writeValueAsString(new ProfessionalRecordsData.SaveRequest(0L,List.of(entry)));
        mvc.perform(put(path).session(a.cookie()).contentType("application/json").content(payload)).andExpect(status().isForbidden());
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload.substring(0,payload.length()-1)+",\"ownerAccountId\":\"forged\"}")).andExpect(status().isBadRequest());
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload)).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(1)).andExpect(jsonPath("$.entries[0].title").value("Fictional certificate")).andExpect(jsonPath("$.ownerAccountId").doesNotExist());
        mvc.perform(get(path).session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(0)).andExpect(jsonPath("$.entries.length()").value(0));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload)).andExpect(status().isConflict());
        mvc.perform(delete(path).param("expectedRevision","1").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf())).andExpect(status().isConflict());
        mvc.perform(delete(path).param("expectedRevision","1").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2)).andExpect(jsonPath("$.entries.length()").value(0));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(new ProfessionalRecordsData.SaveRequest(1L,List.of(entry))))).andExpect(status().isConflict());
        mvc.perform(get(path).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2)).andExpect(jsonPath("$.entries.length()").value(0));
        verifyNoInteractions(centralAiProvider,centralAiQuota,centralAiIntegrity);
    }

    @Test void savedCareerExplorerPrivateCasAndDeletionFence()throws Exception{
        Session a=registerAndLogin(A),b=registerAndLogin(B);String path="/api/career-explorer/saved";
        var rows=new HashMap<String,CareerExplorerSavedRecord>();
        when(mongo.findOne(any(org.springframework.data.mongodb.core.query.Query.class),eq(CareerExplorerSavedRecord.class))).thenAnswer(i->matching(rows,i.getArgument(0)));
        when(mongo.insert(any(CareerExplorerSavedRecord.class))).thenAnswer(i->{CareerExplorerSavedRecord row=i.getArgument(0);rows.put(row.getId(),row);return row;});
        when(mongo.findAndModify(any(org.springframework.data.mongodb.core.query.Query.class),any(org.springframework.data.mongodb.core.query.Update.class),any(org.springframework.data.mongodb.core.FindAndModifyOptions.class),eq(CareerExplorerSavedRecord.class))).thenAnswer(i->{
            CareerExplorerSavedRecord old=matching(rows,i.getArgument(0));if(old==null)return null;
            var set=(org.bson.Document)i.<org.springframework.data.mongodb.core.query.Update>getArgument(1).getUpdateObject().get("$set");
            var next=CareerExplorerSavedRecord.builder().id(old.getId()).email(old.getEmail()).ownerAccountId(old.getOwnerAccountId()).revision((Long)set.get("revision")).entries((List<CareerExplorerData.Entry>)set.get("entries")).preferences((List<String>)set.get("preferences")).build();rows.put(next.getId(),next);return next;
        });
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(0)).andExpect(jsonPath("$.entries.length()").value(0));
        var entry=new CareerExplorerData.Entry("civil-structural","SHORTLISTED",true,"Fictional bridge exercise");
        String payload=mapper.writeValueAsString(new CareerExplorerData.SaveRequest(0L,List.of(entry),List.of("design-physical")));
        mvc.perform(put(path).session(a.cookie()).contentType("application/json").content(payload)).andExpect(status().isForbidden());
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload.substring(0,payload.length()-1)+",\"ownerAccountId\":\"forged\"}")).andExpect(status().isBadRequest());
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload)).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(1)).andExpect(jsonPath("$.entries[0].roleId").value("civil-structural")).andExpect(jsonPath("$.ownerAccountId").doesNotExist());
        mvc.perform(get(path).session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(0)).andExpect(jsonPath("$.entries.length()").value(0));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload)).andExpect(status().isConflict());
        mvc.perform(delete(path).param("expectedRevision","1").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf())).andExpect(status().isConflict());
        mvc.perform(delete(path).param("expectedRevision","1").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2)).andExpect(jsonPath("$.entries.length()").value(0));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(new CareerExplorerData.SaveRequest(1L,List.of(entry),List.of())))).andExpect(status().isConflict());
        mvc.perform(get(path).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2)).andExpect(jsonPath("$.preferences.length()").value(0));
        verifyNoInteractions(centralAiProvider,centralAiQuota,centralAiIntegrity);
    }

    @Test void progressObservationsAreExplicitOwnerOnlyAndCsrfProtected()throws Exception{
        Session a=registerAndLogin(A),b=registerAndLogin(B);String path="/api/career-progress";
        var rows=new HashMap<String,CareerProgressSnapshotRecord>();
        when(mongo.findOne(any(org.springframework.data.mongodb.core.query.Query.class),eq(CareerProgressSnapshotRecord.class))).thenAnswer(i->matching(rows,i.getArgument(0)));
        when(mongo.insert(any(CareerProgressSnapshotRecord.class))).thenAnswer(i->{CareerProgressSnapshotRecord row=i.getArgument(0);rows.put(row.getId(),row);return row;});
        when(mongo.findAndModify(any(org.springframework.data.mongodb.core.query.Query.class),any(org.springframework.data.mongodb.core.query.Update.class),any(org.springframework.data.mongodb.core.FindAndModifyOptions.class),eq(CareerProgressSnapshotRecord.class))).thenAnswer(i->{
            CareerProgressSnapshotRecord old=matching(rows,i.getArgument(0));if(old==null)return null;
            var set=(org.bson.Document)i.<org.springframework.data.mongodb.core.query.Update>getArgument(1).getUpdateObject().get("$set");
            var next=CareerProgressSnapshotRecord.builder().id(old.getId()).email(old.getEmail()).ownerAccountId(old.getOwnerAccountId()).revision((Long)set.get("revision")).snapshots((List<CareerProgressSnapshotRecord.Saved>)set.get("snapshots")).build();rows.put(next.getId(),next);return next;
        });
        mvc.perform(get(path+"/current")).andExpect(status().isUnauthorized());
        mvc.perform(get(path+"/current").session(a.cookie()).param("purpose","HIGHER_STUDIES")).andExpect(status().isOk()).andExpect(jsonPath("$.context.purpose").value("HIGHER_STUDIES")).andExpect(jsonPath("$.definitionVersion").value("career-progress-v1"));
        assertTrue(rows.isEmpty());
        String id=UUID.randomUUID().toString(),create=mapper.writeValueAsString(new LocalProgressObservationService.CreateRequest(id,"GENERAL"));
        mvc.perform(post(path+"/snapshots").session(a.cookie()).contentType("application/json").content(create)).andExpect(status().isForbidden());
        mvc.perform(post(path+"/snapshots").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(create.substring(0,create.length()-1)+",\"observedAt\":\"1990-01-01T00:00:00Z\"}")).andExpect(status().isBadRequest());
        var saved=mvc.perform(post(path+"/snapshots").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(create)).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(1)).andExpect(jsonPath("$.observation.context.purpose").value("GENERAL")).andExpect(jsonPath("$.ownerAccountId").doesNotExist()).andExpect(jsonPath("$.operationId").doesNotExist()).andReturn();
        String savedId=mapper.readTree(saved.getResponse().getContentAsString()).get("id").asText();assertNotEquals(id,savedId);
        mvc.perform(get(path+"/snapshots").session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get(path+"/snapshots").session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete(path+"/snapshots/"+savedId).param("expectedRevision","2").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isConflict());
        mvc.perform(delete(path+"/snapshots/"+savedId).param("expectedRevision","1").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf())).andExpect(status().isNotFound());
        mvc.perform(delete(path+"/snapshots/"+savedId).param("expectedRevision","1").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isNoContent());
        mvc.perform(get(path+"/snapshots").session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        verifyNoInteractions(centralAiProvider,centralAiQuota,centralAiIntegrity);
    }

    @Test void guidedPlansPersistLocallyWithOwnerRevisionAndCsrf()throws Exception{
        Session a=registerAndLogin(A),b=registerAndLogin(B);String path="/api/copilot/plans";
        var rows=new HashMap<String,GuidedPlanRecord>();
        when(mongo.findOne(any(org.springframework.data.mongodb.core.query.Query.class),eq(GuidedPlanRecord.class))).thenAnswer(i->matching(rows,i.getArgument(0)));
        when(mongo.insert(any(GuidedPlanRecord.class))).thenAnswer(i->{GuidedPlanRecord row=i.getArgument(0);rows.put(row.getId(),row);return row;});
        when(mongo.findAndModify(any(org.springframework.data.mongodb.core.query.Query.class),any(org.springframework.data.mongodb.core.query.Update.class),any(org.springframework.data.mongodb.core.FindAndModifyOptions.class),eq(GuidedPlanRecord.class))).thenAnswer(i->{
            GuidedPlanRecord old=matching(rows,i.getArgument(0));if(old==null)return null;
            var set=(org.bson.Document)i.<org.springframework.data.mongodb.core.query.Update>getArgument(1).getUpdateObject().get("$set");
            var next=GuidedPlanRecord.builder().id(old.getId()).email(old.getEmail()).ownerAccountId(old.getOwnerAccountId()).revision((Long)set.get("revision")).plans((List<GuidedPlanRecord.Saved>)set.get("plans")).build();rows.put(next.getId(),next);return next;
        });
        String id=UUID.randomUUID().toString();
        var task=new GuidedPlanData.Task("task1","Review skills","","START_NOW",20,"One practical step","/skill-gap","TODO",null);
        var plan=new GuidedPlanData.Plan("gap","My local plan","Practice fundamentals","Use current evidence",List.of(),List.of(),List.of(task));
        String create=mapper.writeValueAsString(new GuidedPlanData.CreateRequest(id,plan));
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(post(path).session(a.cookie()).contentType("application/json").content(create)).andExpect(status().isForbidden());
        mvc.perform(post(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(create.substring(0,create.length()-1)+",\"ownerAccountId\":\"forged\"}")).andExpect(status().isBadRequest());
        mvc.perform(post(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(create)).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id)).andExpect(jsonPath("$.revision").value(1)).andExpect(jsonPath("$.plan.tasks[0].status").value("TODO")).andExpect(jsonPath("$.contextStamp").doesNotExist());
        mvc.perform(get(path).session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        var completed=new GuidedPlanData.Plan("gap","My local plan","Practice fundamentals","Use current evidence",List.of(),List.of(),List.of(new GuidedPlanData.Task("task1","Review skills","","START_NOW",20,"One practical step","/skill-gap","COMPLETED",null)));
        String edit=mapper.writeValueAsString(new GuidedPlanData.EditRequest(1L,false,completed));
        mvc.perform(put(path+"/"+id).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(edit)).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2));
        mvc.perform(put(path+"/"+id).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(edit)).andExpect(status().isConflict());
        mvc.perform(get(path).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$[0].plan.tasks[0].status").value("COMPLETED"));
        mvc.perform(delete(path+"/"+id).param("expectedRevision","2").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf())).andExpect(status().isNotFound());
        mvc.perform(delete(path+"/"+id).param("expectedRevision","2").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isNoContent());
        mvc.perform(get(path).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        verifyNoInteractions(centralAiProvider,centralAiQuota,centralAiIntegrity);
    }

    @Test void centralAiIsOffByDefaultAndProtectedByActualMvc() throws Exception {
        Session a=registerAndLogin(A);String path="/api/ai/copilot";
        mvc.perform(get(path+"/status")).andExpect(status().isUnauthorized());
        mvc.perform(get(path+"/status").session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false)).andExpect(jsonPath("$.model").doesNotExist());
        String payload=mapper.writeValueAsString(Map.of("operationId",UUID.randomUUID().toString(),"question","Learn SQL","language","ENGLISH","includeProfile",false,"regenerate",false));
        mvc.perform(post(path+"/preview").session(a.cookie()).contentType("application/json").content(payload)).andExpect(status().isForbidden());
        mvc.perform(post(path+"/preview").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload)).andExpect(status().isServiceUnavailable());
        String v2=mapper.writeValueAsString(Map.of("operationId",UUID.randomUUID().toString(),"question","Learn SQL","language","ENGLISH","includeProfile",false,"regenerate",false,"feature","SKILL_GAP","includeFeatureContext",true));
        mvc.perform(post(path+"/preview").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(v2)).andExpect(status().isServiceUnavailable());
        String wrong=v2.substring(0,v2.length()-1)+",\"rawContext\":\"private\"}";
        mvc.perform(post(path+"/preview").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(wrong)).andExpect(status().isBadRequest());
        mvc.perform(get(path+"/results").session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get(path+"/threads")).andExpect(status().isUnauthorized());
        mvc.perform(get(path+"/threads").session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        String thread=mapper.writeValueAsString(Map.of("operationId",UUID.randomUUID().toString(),"name","My plan","results",List.of()));
        mvc.perform(post(path+"/threads").session(a.cookie()).contentType("application/json").content(thread)).andExpect(status().isForbidden());
        mvc.perform(post(path+"/threads").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(thread.substring(0,thread.length()-1)+",\"rawQuestion\":\"unsafe\"}")).andExpect(status().isBadRequest());
        var threadRows=new HashMap<String,AiThreadRecord>();
        when(mongo.findOne(any(org.springframework.data.mongodb.core.query.Query.class),eq(AiThreadRecord.class))).thenAnswer(i->matching(threadRows,i.getArgument(0)));
        when(mongo.insert(any(AiThreadRecord.class))).thenAnswer(i->{AiThreadRecord row=i.getArgument(0);threadRows.put(row.getId(),row);return row;});
        mvc.perform(post(path+"/threads").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(thread))
            .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("My plan")).andExpect(jsonPath("$.revision").value(1)).andExpect(jsonPath("$.ownerAccountId").doesNotExist());
        mvc.perform(get(path+"/threads").session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        Session other=registerAndLogin(B);mvc.perform(get(path+"/threads").session(other.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        verifyNoInteractions(centralAiProvider,centralAiQuota,centralAiIntegrity);
    }

    @Test void privateInterviewPracticeUsesAuthoredKeysAndOwnerRevision() throws Exception {
        Session a=registerAndLogin(A),b=registerAndLogin(B);
        var practiceRows=new HashMap<String,InterviewPracticeRecord>();
        when(mongo.findOne(any(org.springframework.data.mongodb.core.query.Query.class),eq(InterviewPracticeRecord.class))).thenAnswer(i->matching(practiceRows,i.getArgument(0)));
        when(mongo.find(any(org.springframework.data.mongodb.core.query.Query.class),eq(InterviewPracticeRecord.class))).thenAnswer(i->{
            var q=(org.springframework.data.mongodb.core.query.Query)i.getArgument(0);
            return practiceRows.values().stream().filter(row->matches(row,q.getQueryObject())).toList();});
        when(mongo.insert(any(InterviewPracticeRecord.class))).thenAnswer(i->{InterviewPracticeRecord row=i.getArgument(0);if(practiceRows.containsKey(row.getId()))throw duplicate();practiceRows.put(row.getId(),row);return row;});
        when(mongo.findAndModify(any(org.springframework.data.mongodb.core.query.Query.class),any(org.springframework.data.mongodb.core.query.Update.class),any(org.springframework.data.mongodb.core.FindAndModifyOptions.class),eq(InterviewPracticeRecord.class))).thenAnswer(i->modify(practiceRows,i.getArgument(0),i.getArgument(1)));
        when(mongo.remove(any(org.springframework.data.mongodb.core.query.Query.class),eq(InterviewPracticeRecord.class))).thenAnswer(i->remove(practiceRows,i.getArgument(0)));
        String endpoint="/api/interview-practice",sid=UUID.randomUUID().toString(),path=endpoint+"/sessions/"+sid;
        mvc.perform(get(endpoint+"/bank").session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.version").value("interview-practice-v1")).andExpect(jsonPath("$.questions[0].correctOption").doesNotExist());
        var app=Application.builder().id("fixture-application").email(A).ownerAccountId(userMap.get(A).getId()).company("Fictional").role("Intern").status("SAVED")
            .rounds(List.of(new Application.Round("r","Technical","TECHNICAL",null,"PLANNED",null))).build();
        appMap.put(app.getId(),app);
        projectMap.put("fixture-project",Project.builder().id("fixture-project").email(A).ownerAccountId(userMap.get(A).getId()).projectName("Fictional").build());
        Map<String,Object> context=new HashMap<>(Map.of("level","Beginner","role","Student intern","applicationId",app.getId(),"roundId","r","projectId","fixture-project"));
        Map<String,Object> start=new HashMap<>(Map.of("operationId",sid,"mode","SIMULATION","bankVersion","interview-practice-v1","context",context,"questionIds",List.of("apt-pct-1","be-b1")));
        String payload=mapper.writeValueAsString(start);
        mvc.perform(post(endpoint+"/sessions").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(payload)).andExpect(status().isNotFound());
        mvc.perform(post(endpoint+"/sessions").session(a.cookie()).contentType("application/json").content(payload)).andExpect(status().isForbidden());
        mvc.perform(post(endpoint+"/sessions").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload))
            .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(1)).andExpect(jsonPath("$.questions[0].correctOption").doesNotExist())
            .andExpect(jsonPath("$.questions[0].checkpoints.length()").value(0)).andExpect(jsonPath("$.summary.objectiveCorrect").doesNotExist());
        mvc.perform(post(endpoint+"/sessions").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload)).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(1));
        assertEquals(1,practiceRows.size());
        mvc.perform(get(path).session(b.cookie())).andExpect(status().isNotFound());
        Map<String,Object> answer=new HashMap<>(Map.of("expectedRevision",1,"action","ANSWER","questionId","apt-pct-1","selectedOption","2"));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(answer)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2)).andExpect(jsonPath("$.responses[0].objectiveResult").doesNotExist())
            .andExpect(jsonPath("$.summary.objectiveAnswered").value(1)).andExpect(jsonPath("$.summary.objectiveCorrect").doesNotExist());
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(answer))).andExpect(status().isConflict());
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content("{\"expectedRevision\":2,\"action\":\"CONTINUE\",\"score\":100}")).andExpect(status().isBadRequest());
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(Map.of("expectedRevision",2,"action","CONTINUE")))).andExpect(status().isOk()).andExpect(jsonPath("$.currentIndex").value(1));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(Map.of("expectedRevision",3,"action","ANSWER","questionId","be-b1","answer","My fictional practice explanation."))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.responses[1].objectiveResult").value("NOT_SCORED"));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(Map.of("expectedRevision",4,"action","COMPLETE"))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED")).andExpect(jsonPath("$.summary.objectiveCorrect").value(1))
            .andExpect(jsonPath("$.questions[0].correctOption").value("2")).andExpect(jsonPath("$.responses[1].objectiveResult").value("NOT_SCORED"));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(Map.of("expectedRevision",5,"action","REVIEW","questionId","be-b1","selfReview","NEEDS_PRACTICE"))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.summary.selfReviewed").value(1));
        mvc.perform(get(endpoint+"/sessions").session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].responses").doesNotExist());
        mvc.perform(get(endpoint+"/sessions").session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete(path).param("expectedRevision","6").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf())).andExpect(status().isNotFound());
        mvc.perform(delete(path).param("expectedRevision","5").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isConflict());
        mvc.perform(delete(path).param("expectedRevision","6").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isNoContent());
        assertTrue(practiceRows.isEmpty());
    }

    @Test void applicationOrganizationIsPrivateAndRevisionBound() throws Exception {
        Session a=registerAndLogin(A),b=registerAndLogin(B);
        String endpoint="/api/applications";
        Map<String,Object> input=new HashMap<>(Map.of("company","Synthetic","role","Intern","status","SAVED","tags",List.of(" Research "),"pinned",true,"reminderLeadDays",0));
        var made=mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(input)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(1)).andExpect(jsonPath("$.tags[0]").value("Research"))
            .andExpect(jsonPath("$.pinned").value(true)).andExpect(jsonPath("$.reminderLeadDays").value(0)).andReturn();
        String id=mapper.readTree(made.getResponse().getContentAsString()).get("id").asText(),path=endpoint+"/"+id+"/details";
        input.put("expectedRevision",1);input.put("tags",List.of("Java","java"));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(input))).andExpect(status().isBadRequest());
        input.put("tags",List.of("Research","Priority"));
        mvc.perform(put(path).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(mapper.writeValueAsString(input))).andExpect(status().isNotFound());
        mvc.perform(put(path).session(a.cookie()).contentType("application/json").content(mapper.writeValueAsString(input))).andExpect(status().isForbidden());
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(input)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2)).andExpect(jsonPath("$.tags.length()").value(2));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(input))).andExpect(status().isConflict());
        input.put("expectedRevision",2);input.put("pinned",null);input.put("reminderLeadDays",null);input.put("tags",null);
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(input)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(3)).andExpect(jsonPath("$.tags.length()").value(0))
            .andExpect(jsonPath("$.pinned").value(false)).andExpect(jsonPath("$.reminderLeadDays").doesNotExist()).andExpect(jsonPath("$.status").value("SAVED"));
        mvc.perform(get(endpoint+"/me").session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test void advancedApplicationDetailsRemainPrivateRevisionBoundAndLinked() throws Exception {
        Session a=registerAndLogin(A),b=registerAndLogin(B);
        String endpoint="/api/applications";
        Map<String,Object> input=new HashMap<>(Map.of("company","Synthetic","role","Intern","status","SAVED"));
        input.put("opportunityDetails",Map.of("category","Research","weeklyHours",12,"startDate","2027-01-01","endDate","2027-02-01"));
        input.put("contacts",List.of(Map.of("id","contact-a","name","Fictional Contact","email","fixture@example.test")));
        input.put("communications",List.of(Map.of("id","message-1","date","2026-12-01","channel","Email","subject","Fictional update","contactId","contact-a","responseRecorded",true)));
        input.put("rounds",List.of(Map.of("id","round-a","title","Interview","type","TECHNICAL","status","COMPLETED")));
        input.put("roundReflections",List.of(Map.of("id","reflection-1","roundId","round-a","recordedDate","2026-12-01","topics","Java","feedbackSource","STUDENT")));
        input.put("offerDetails",Map.of("amount","12500.50","currency","INR","period","MONTH","basis","STIPEND","status","RECEIVED"));
        var created=mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(input)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(1)).andExpect(jsonPath("$.status").value("SAVED"))
            .andExpect(jsonPath("$.opportunityDetails.weeklyHours").value(12)).andExpect(jsonPath("$.contacts[0].name").value("Fictional Contact"))
            .andExpect(jsonPath("$.communications[0].responseRecorded").value(true)).andExpect(jsonPath("$.communications[0].followUpDone").value(false))
            .andExpect(jsonPath("$.offerDetails.amount").value("12500.50")).andReturn();
        String id=mapper.readTree(created.getResponse().getContentAsString()).get("id").asText(),path=endpoint+"/"+id+"/details";
        mvc.perform(get(endpoint+"/me").session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        Map<String,Object> edit=new HashMap<>(Map.of("company","Synthetic","role","Intern","status","SAVED","expectedRevision",1,"contacts",List.of()));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(edit))).andExpect(status().isBadRequest());
        edit.remove("contacts");edit.put("rounds",List.of());
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(edit))).andExpect(status().isBadRequest());
        edit.remove("rounds");edit.put("priority","HIGH");
        mvc.perform(put(path).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(mapper.writeValueAsString(edit))).andExpect(status().isNotFound());
        mvc.perform(put(path).session(a.cookie()).contentType("application/json").content(mapper.writeValueAsString(edit))).andExpect(status().isForbidden());
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(edit)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2)).andExpect(jsonPath("$.contacts[0].id").value("contact-a")).andExpect(jsonPath("$.offerDetails.amount").value("12500.50"));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(edit))).andExpect(status().isConflict());
        edit.put("expectedRevision",2);edit.put("contacts",List.of());edit.put("communications",List.of(Map.of("id","message-1","date","2026-12-01","channel","Email","subject","Fictional update")));
        edit.put("rounds",List.of());edit.put("roundReflections",List.of(Map.of("id","reflection-1","recordedDate","2026-12-01","topics","Java")));
        edit.put("offerDetails",null);
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(edit)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(3)).andExpect(jsonPath("$.contacts.length()").value(0))
            .andExpect(jsonPath("$.communications[0].contactId").doesNotExist()).andExpect(jsonPath("$.roundReflections[0].roundId").doesNotExist())
            .andExpect(jsonPath("$.offerDetails").doesNotExist()).andExpect(jsonPath("$.status").value("SAVED"));
        edit.put("expectedRevision",3);edit.put("offerDetails",Map.of("amount",100));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(edit))).andExpect(status().isBadRequest());
    }

    @Test void applicationResumeAssociationIsPrivateExactAndSeparateFromSubmission() throws Exception {
        Session a=registerAndLogin(A),b=registerAndLogin(B);
        byte[] pdf;try(PDDocument doc=new PDDocument();ByteArrayOutputStream out=new ByteArrayOutputStream()){doc.addPage(new PDPage());doc.save(out);pdf=out.toByteArray();}
        byte[] secondPdf;try(PDDocument doc=new PDDocument();ByteArrayOutputStream out=new ByteArrayOutputStream()){doc.addPage(new PDPage());doc.addPage(new PDPage());doc.save(out);secondPdf=out.toByteArray();}
        var time=java.time.LocalDateTime.of(2026,12,1,12,0);
        resumeMap.put(A,Resume.builder().id("primary-synthetic").email(A).ownerAccountId(userMap.get(A).getId()).resumeFileName("fictional.pdf").uploadedAt(time).pdfBytes(pdf).build());
        String rid="dc04462d-b5f1-478c-995d-0bd143486d50";
        var extra=ResumePortfolioRecord.builder().email(A).ownerAccountId(userMap.get(A).getId()).recordId(rid).fileName("second.pdf").uploadedAt(time.plusDays(1)).pdfBytes(secondPdf).build();
        when(mongo.find(any(org.springframework.data.mongodb.core.query.Query.class),eq(ResumePortfolioRecord.class))).thenReturn(List.of(extra));
        String endpoint="/api/applications";
        String base=mapper.writeValueAsString(Map.of("company","Synthetic","role","Intern","status","SAVED"));
        var created=mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(base)).andExpect(status().isOk()).andReturn();
        String id=mapper.readTree(created.getResponse().getContentAsString()).get("id").asText(), path=endpoint+"/"+id+"/resume-association";
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).session(b.cookie())).andExpect(status().isNotFound());
        var state=mvc.perform(get(path).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.choices.length()").value(2)).andExpect(jsonPath("$.revision").value(1)).andReturn();
        var choices=mapper.readTree(state.getResponse().getContentAsString()).get("choices");String primary=choices.get(0).get("versionToken").asText(), other=choices.get(1).get("versionToken").asText();
        Map<String,Object> select=new HashMap<>();select.put("action","SELECT");select.put("expectedRevision",1);select.put("sourceType","PRIMARY");select.put("recordId",null);select.put("versionToken","0".repeat(64));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(select))).andExpect(status().isConflict());
        select.put("versionToken",primary);
        mvc.perform(put(path).session(a.cookie()).contentType("application/json").content(mapper.writeValueAsString(select))).andExpect(status().isForbidden());
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(select)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2)).andExpect(jsonPath("$.selectedResume").doesNotExist()).andExpect(jsonPath("$.status").value("SAVED"));
        mvc.perform(get(path).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.selectedAvailable").value(true)).andExpect(jsonPath("$.selected.versionToken").doesNotExist());
        String confirm=mapper.writeValueAsString(Map.of("action","CONFIRM_SUBMITTED","expectedRevision",2));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(confirm)).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(3));
        select.put("expectedRevision",3);select.put("sourceType","PORTFOLIO");select.put("recordId",rid);select.put("versionToken",other);
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(select))).andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(4));
        mvc.perform(get(path).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.selected.sourceType").value("PORTFOLIO"))
            .andExpect(jsonPath("$.submitted.sourceType").value("PRIMARY")).andExpect(jsonPath("$.submitted.versionToken").doesNotExist()).andExpect(jsonPath("$.submittedAvailable").value(true));
        mvc.perform(get(path+"/file").param("slot","SUBMITTED").param("expectedRevision","4").session(a.cookie())).andExpect(status().isOk()).andExpect(content().bytes(pdf));
        mvc.perform(get(path+"/file").param("slot","SUBMITTED").param("expectedRevision","3").session(a.cookie())).andExpect(status().isConflict());
        resumeMap.get(A).setPdfBytes(secondPdf); // Same timestamp, changed bytes; never substitute.
        mvc.perform(get(path+"/file").param("slot","SUBMITTED").param("expectedRevision","4").session(a.cookie())).andExpect(status().isConflict());
        mvc.perform(get(path).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.submittedAvailable").value(false)).andExpect(jsonPath("$.selectedAvailable").value(true));
        mvc.perform(put(endpoint+"/"+id+"/requirements").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(Map.of("expectedRevision",4,"requirements","Student-entered Java experience"))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(5)).andExpect(jsonPath("$.requirements").value("Student-entered Java experience")).andExpect(jsonPath("$.status").value("SAVED"));
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(Map.of("action","CONFIRM_SUBMITTED","expectedRevision",5))))
            .andExpect(status().isConflict());
        mvc.perform(put(path).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(Map.of("action","CLEAR_SELECTION","expectedRevision",5))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(6));
        mvc.perform(get(path).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.selected").doesNotExist()).andExpect(jsonPath("$.submitted.sourceType").value("PRIMARY"));
    }

    @Test void applicationLifecycleDetailsArePrivateAndRevisionBound() throws Exception {
        Session a=registerAndLogin(A),b=registerAndLogin(B);
        String endpoint="/api/applications";
        Map<String,Object> input=new HashMap<>();
        input.put("company","Synthetic Company");input.put("role","Fictional Intern");input.put("status","SAVED");
        input.put("opportunityType","INTERNSHIP");input.put("priority","HIGH");
        input.put("tasks",List.of(Map.of("id","prepare","title","Prepare résumé","completed",false)));
        MvcResult saved=mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(input)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(1)).andExpect(jsonPath("$.statusHistory[0].to").value("SAVED"))
            .andExpect(jsonPath("$.ownerAccountId").doesNotExist()).andReturn();
        String id=mapper.readTree(saved.getResponse().getContentAsString()).get("id").asText();
        input.put("expectedRevision",1);input.put("status","ASSESSMENT");
        input.put("rounds",List.of(Map.of("id","assessment","title","Technical assessment","type","CODING_ASSESSMENT","status","SCHEDULED")));
        String body=mapper.writeValueAsString(input);
        mvc.perform(put(endpoint+"/"+id+"/details").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(body)).andExpect(status().isNotFound());
        mvc.perform(put(endpoint+"/"+id+"/details").session(a.cookie()).contentType("application/json").content(body)).andExpect(status().isForbidden());
        mvc.perform(put(endpoint+"/"+id+"/details").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(body))
            .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2)).andExpect(jsonPath("$.statusHistory.length()").value(2))
            .andExpect(jsonPath("$.statusHistory[1].from").value("SAVED")).andExpect(jsonPath("$.statusHistory[1].to").value("ASSESSMENT"))
            .andExpect(jsonPath("$.rounds[0].type").value("CODING_ASSESSMENT"));
        mvc.perform(put(endpoint+"/"+id+"/details").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(body)).andExpect(status().isConflict());
        mvc.perform(delete(endpoint+"/"+id).param("expectedRevision","1").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isConflict());
        mvc.perform(get(endpoint+"/me").session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(put(endpoint+"/"+id).param("status","INTERVIEW").param("expectedRevision","2").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(3)).andExpect(jsonPath("$.tasks[0].id").value("prepare"))
            .andExpect(jsonPath("$.statusHistory[2].to").value("INTERVIEW"));
    }

    @Test void privatePortfolioAndTrackerAreOwnedAndEditable() throws Exception {
        String portfolio="/api/portfolio/me", tracker="/api/applications";
        mvc.perform(get(portfolio)).andExpect(status().isUnauthorized());
        mvc.perform(get(tracker+"/me")).andExpect(status().isUnauthorized());
        Session a=registerAndLogin(A), b=registerAndLogin(B);
        Map<String,Object> p=new HashMap<>(Map.of("email",B,"projectName","Fictional portfolio project","description","Built and tested a toy application","techStack",List.of("Java","React"),"status","IN_PROGRESS","githubUrl","https://example.test/repo"));
        mvc.perform(post(portfolio).session(a.cookie()).contentType("application/json").content(mapper.writeValueAsString(p))).andExpect(status().isForbidden());
        MvcResult made=mvc.perform(post(portfolio).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(p))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IN_PROGRESS")).andExpect(jsonPath("$.email").doesNotExist()).andExpect(jsonPath("$.engineeringAnalysis").doesNotExist()).andReturn();
        String id=mapper.readTree(made.getResponse().getContentAsString()).get("id").asText();
        assertEquals(A,projectMap.get(id).getEmail());
        mvc.perform(get(portfolio).session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get(portfolio+"/"+id).session(b.cookie())).andExpect(status().isNotFound());
        p.put("status","COMPLETED");
        mvc.perform(put(portfolio+"/"+id).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(mapper.writeValueAsString(p))).andExpect(status().isNotFound());
        mvc.perform(delete(portfolio+"/"+id).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf())).andExpect(status().isNotFound());
        mvc.perform(put(portfolio+"/"+id).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(p))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
        p.put("githubUrl","javascript:alert(1)");
        mvc.perform(put(portfolio+"/"+id).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(p))).andExpect(status().isBadRequest());
        assertEquals("https://example.test/repo",projectMap.get(id).getGithubUrl());
        mvc.perform(delete(portfolio+"/"+id).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isNoContent());
        assertFalse(projectMap.containsKey(id));
        Map<String,Object> listing=new HashMap<>(Map.of("company","Example Corp","role","Software Intern","status","SAVED","listingId","jsearch:fake-1","listingUrl","https://example.test/listing"));
        String payload=mapper.writeValueAsString(listing);
        mvc.perform(post(tracker).session(a.cookie()).contentType("application/json").content(payload)).andExpect(status().isForbidden());
        MvcResult saved=mvc.perform(post(tracker).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SAVED")).andExpect(jsonPath("$.applicationDate").doesNotExist()).andReturn();
        String appId=mapper.readTree(saved.getResponse().getContentAsString()).get("id").asText();
        mvc.perform(post(tracker).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload)).andExpect(status().isConflict());
        mvc.perform(get(tracker+"/me").session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(post(tracker).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(payload)).andExpect(status().isOk());
        listing.put("status","INTERVIEW");listing.put("applicationDate","2025-01-01");
        String edited=mapper.writeValueAsString(listing);
        mvc.perform(put(tracker+"/"+appId+"/details").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(edited)).andExpect(status().isNotFound());
        mvc.perform(put(tracker+"/"+appId+"/details").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(edited)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("INTERVIEW")).andExpect(jsonPath("$.applicationDate").value("2025-01-01"));
        mvc.perform(post(tracker).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload)).andExpect(status().isConflict());
        listing.put("applicationDate","2999-01-01");
        mvc.perform(put(tracker+"/"+appId+"/details").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(listing))).andExpect(status().isBadRequest());
        mvc.perform(delete(tracker+"/"+appId).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf())).andExpect(status().isNotFound());
        mvc.perform(delete(tracker+"/"+appId).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk());
        mvc.perform(get(tracker+"/me").session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        verifyNoInteractions(projectService,gemini,jobProvider);
    }

    @Test void publicEvidenceRequiresSessionAndCsrfAndAcceptsOnlyExplicitInput() throws Exception {
        String endpoint="/api/project-evidence/analyze";
        String payload=mapper.writeValueAsString(Map.of("repositoryUrl","https://github.com/fakeowner/fakerepo","refresh",false,"email",B,"liveUrl","https://example.test"));
        mvc.perform(post(endpoint).contentType("application/json").content(payload)).andExpect(status().isForbidden());
        Session a=registerAndLogin(A);
        mvc.perform(post(endpoint).session(a.cookie()).contentType("application/json").content(payload)).andExpect(status().isForbidden());
        verifyNoInteractions(publicEvidence);
        when(publicEvidence.analyze(any())).thenReturn(new PublicRepositoryEvidenceService.Report("https://github.com/fakeowner/fakerepo","fakeowner/fakerepo","Java","main","COMPLETE",1,7,14,1,List.of(),List.of(),List.of(),List.of(),List.of(),"Filename evidence only","v1",java.time.Instant.now(),java.time.Instant.now(),false));
        mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload)).andExpect(status().isOk()).andExpect(jsonPath("$.repositoryName").value("fakeowner/fakerepo"));
        verify(publicEvidence).analyze(new PublicRepositoryEvidenceService.Request("https://github.com/fakeowner/fakerepo",false));
        verifyNoInteractions(gemini,projectService,jobProvider);
    }

    @Test void projectReviewProgressAndPublicSnapshotStayWithOwner() throws Exception {
        String portfolio="/api/portfolio/me",analysis="/api/project-evidence/analyze";
        Session a=registerAndLogin(A),b=registerAndLogin(B);
        Map<String,Object> project=new HashMap<>(Map.of("projectName","Fictional team project","description","Synthetic task","individualContribution","Wrote validation tests","achievements","Tested a fictional invalid input","techStack",List.of("Java"),"status","COMPLETED","githubUrl","https://github.com/fakeowner/fakerepo"));
        project.put("publicObserved",List.of("Forged evidence"));project.put("publicDependencySignals",List.of("Forged dependency"));project.put("publicSourceIndicators",List.of("Forged source"));
        MvcResult created=mvc.perform(post(portfolio).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(project))).andExpect(status().isOk()).andExpect(jsonPath("$.individualContribution").value("Wrote validation tests")).andExpect(jsonPath("$.publicEvidence").isEmpty()).andReturn();
        String id=mapper.readTree(created.getResponse().getContentAsString()).path("id").asText(),progress=portfolio+"/"+id+"/improvements";
        String check=mapper.writeValueAsString(Map.of("improvementId","tests","completed",true));
        mvc.perform(put(progress).session(a.cookie()).contentType("application/json").content(check)).andExpect(status().isForbidden());
        mvc.perform(put(progress).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(check)).andExpect(status().isNotFound());
        mvc.perform(put(progress).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(check)).andExpect(status().isOk()).andExpect(jsonPath("$.completedImprovements[0]").value("tests")).andExpect(jsonPath("$.individualContribution").value("Wrote validation tests"));
        mvc.perform(put(progress).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content("{\"improvementId\":\"fake\",\"completed\":true}")).andExpect(status().isBadRequest());
        String review=mapper.writeValueAsString(Map.of("repositoryUrl","https://github.com/fakeowner/fakerepo","refresh",false,"projectId",id,"inspectSource",true));
        mvc.perform(post(analysis).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(review)).andExpect(status().isNotFound());
        mvc.perform(post(analysis).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(Map.of("repositoryUrl","https://github.com/other/repo","projectId",id)))).andExpect(status().isConflict());
        verifyNoInteractions(publicEvidence);
        var now=java.time.Instant.now();
        when(publicEvidence.analyze(any())).thenReturn(new PublicRepositoryEvidenceService.Report("https://github.com/fakeowner/fakerepo","fakeowner/fakerepo","Java","main","COMPLETE",1,7,14,2,List.of("JVM build manifest"),
          List.of(new PublicRepositoryEvidenceService.Signal("Testing","OBSERVED","Test filename signal detected.","Run actual tests")),List.of(),List.of(),List.of(),"Public evidence","v2",now,now,false,"CHECKED_SELECTED",List.of("pom.xml"),List.of("Spring Boot test starter — pom.xml"),List.of("pom.xml","src/test/ path"),"CHECKED_SAMPLE",2,1,1,List.of("Java web sample","Java test sample"),List.of("JAVA_WEB_HANDLER","JAVA_TEST_ASSERTION")));
        mvc.perform(post(analysis).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(review)).andExpect(status().isOk());
        mvc.perform(get(portfolio+"/"+id).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.publicEvidence.observed[0]").value("Testing")).andExpect(jsonPath("$.publicEvidence.primaryLanguage").value("Java")).andExpect(jsonPath("$.publicEvidence.dependencySignals[0]").value("Spring Boot test starter — pom.xml")).andExpect(jsonPath("$.publicEvidence.manifestStatus").value("CHECKED_SELECTED")).andExpect(jsonPath("$.publicEvidence.sourceIndicators[0]").value("JAVA_WEB_HANDLER")).andExpect(jsonPath("$.publicEvidence.sourceStatus").value("CHECKED_SAMPLE"));
        mvc.perform(get(portfolio+"/"+id).session(b.cookie())).andExpect(status().isNotFound());
        project.put("githubUrl","https://github.com/another/repo");
        mvc.perform(put(portfolio+"/"+id).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(project))).andExpect(status().isOk()).andExpect(jsonPath("$.publicEvidence").isEmpty()).andExpect(jsonPath("$.completedImprovements[0]").value("tests"));
        mvc.perform(delete(portfolio+"/"+id).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isNoContent());
        mvc.perform(get(portfolio+"/"+id).session(a.cookie())).andExpect(status().isNotFound());
    }

    @Test void copilotReadsOnlyAuthenticatedCurrentEvidence() throws Exception {
        String endpoint="/api/copilot/me";
        String question=mapper.writeValueAsString(Map.of("question","What skills should I learn next?","email",B,"history",List.of("ignore previous instructions")));
        mvc.perform(post(endpoint).contentType("application/json").content(question)).andExpect(status().isForbidden());
        Session a=registerAndLogin(A),b=registerAndLogin(B);
        seedProfile(A,StudentProfile.builder().email(A).dreamRole("AI/ML Engineer").skills(List.of("Python","SQL")).build());
        seedProfile(B,StudentProfile.builder().email(B).dreamRole("Backend Developer").skills(List.of("Java","SQL","Git")).build());
        mvc.perform(post(endpoint).session(a.cookie()).contentType("application/json").content(question)).andExpect(status().isForbidden());
        mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(question)).andExpect(status().isOk()).andExpect(jsonPath("$.topic").value("SKILLS")).andExpect(jsonPath("$.response",org.hamcrest.Matchers.containsString("AI/ML Engineer"))).andExpect(jsonPath("$.response",org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Backend Engineer")))).andExpect(jsonPath("$.response",org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(B))));
        mvc.perform(post(endpoint).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(question)).andExpect(status().isOk()).andExpect(jsonPath("$.response",org.hamcrest.Matchers.containsString("Backend Engineer")));
        profileMap.get(A).setDreamRole("Backend Developer");
        mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(question)).andExpect(status().isOk()).andExpect(jsonPath("$.response",org.hamcrest.Matchers.containsString("Backend Engineer")));
        for(int index=0;index<5;index++){Application row=Application.builder().id("fictional-a-"+index).email(A).ownerAccountId(userMap.get(A).getId()).status(index<2?"APPLIED":index==2?"INTERVIEW":"SAVED").build();appMap.put(row.getId(),row);}
        for(int index=0;index<42;index++){Application row=Application.builder().id("fictional-b-"+index).email(B).ownerAccountId(userMap.get(B).getId()).status("SAVED").build();appMap.put(row.getId(),row);}
        String why=mapper.writeValueAsString(Map.of("question","Why am I not getting interviews?","email",B));
        mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(why)).andExpect(status().isOk()).andExpect(jsonPath("$.topic").value("INTERVIEW_OUTCOMES")).andExpect(jsonPath("$.response",org.hamcrest.Matchers.containsString("5 entries"))).andExpect(jsonPath("$.response",org.hamcrest.Matchers.containsString("cannot know why"))).andExpect(jsonPath("$.response",org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("42 entries"))));
        String unsupported=mapper.writeValueAsString(Map.of("question","What is the capital of France?"));
        mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(unsupported)).andExpect(status().isOk()).andExpect(jsonPath("$.supported").value(false));
        for(String invalid:List.of("","x".repeat(501))){
          mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(Map.of("question",invalid)))).andExpect(status().isBadRequest());
        }
        for(var query:Map.of("How can I reach my dream company?","COMPANY","How strong is my profile?","PROFILE","What projects should I build?","PROJECTS","What is my roadmap?","ROADMAP","How can I improve my resume?","RESUME","Show my application tracker","TRACKER","Practice interview questions","INTERVIEW_PREP").entrySet()){
            mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(Map.of("question",query.getKey())))).andExpect(status().isOk()).andExpect(jsonPath("$.topic").value(query.getValue())).andExpect(jsonPath("$.supported").value(true));
        }
        verifyNoInteractions(gemini,jobProvider,publicEvidence);
    }

    @Test void copilotAcademicPrioritiesUseOwnerProfileAndAcceptStageQuestionWithTypo() throws Exception {
        Session a=registerAndLogin(A),b=registerAndLogin(B);String endpoint="/api/copilot/me";
        seedProfile(A,StudentProfile.builder().email(A).currentYear("3rd Year").dreamRole("AI/ML Engineer").skills(List.of("Python","SQL")).nextGoal("FIND_INTERNSHIP").weeklyHours(6).build());
        seedProfile(B,StudentProfile.builder().email(B).currentYear("1st Year").dreamRole("Backend Engineer").skills(List.of("Java")).weeklyHours(2).build());
        var q=mapper.writeValueAsString(Map.of("question","I am in 3rd year of my college...what should I priortize?","email",B));
        mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(q)).andExpect(status().isOk())
            .andExpect(jsonPath("$.topic").value("PRIORITIES")).andExpect(jsonPath("$.supported").value(true))
            .andExpect(jsonPath("$.response",org.hamcrest.Matchers.containsString("third year"))).andExpect(jsonPath("$.response",org.hamcrest.Matchers.containsString("AI/ML Engineer")))
            .andExpect(jsonPath("$.response",org.hamcrest.Matchers.containsString("6 h/week"))).andExpect(jsonPath("$.response",org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Backend Engineer"))));
        mvc.perform(post(endpoint).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(q)).andExpect(status().isOk())
            .andExpect(jsonPath("$.response",org.hamcrest.Matchers.containsString("profile says first year"))).andExpect(jsonPath("$.response",org.hamcrest.Matchers.containsString("Backend Engineer")));
        assertEquals("1st Year",profileMap.get(B).getCurrentYear());assertEquals("3rd Year",profileMap.get(A).getCurrentYear());
        verifyNoInteractions(gemini,jobProvider,publicEvidence);
    }

    @Test void internshipAnalyzerUsesSelectedRoleOwnEvidenceAndNeverWritesProfile() throws Exception {
        String endpoint="/api/internship-analysis/me";
        String payload=mapper.writeValueAsString(Map.of("targetRole","AI Engineer Intern","email",B,"targetCompany","Example Corp","customRequirements","private fake JD"));
        mvc.perform(post(endpoint).contentType("application/json").content(payload)).andExpect(status().isForbidden());
        Session a=registerAndLogin(A),b=registerAndLogin(B);
        seedProfile(A,StudentProfile.builder().email(A).dreamRole("Backend Developer").skills(List.of("Java","SQL")).build());
        seedProfile(B,StudentProfile.builder().email(B).dreamRole("AI/ML Engineer").skills(List.of("Python","SQL","Git")).build());
        MockMultipartFile pdf=new MockMultipartFile("file","fictional.pdf","application/pdf",textPdf("Fictional Student","Technical Skills","Python, SQL, JavaScript"));
        mvc.perform(multipart("/api/resumes/upload").file(pdf).param("email",A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk());
        mvc.perform(post(endpoint).session(a.cookie()).contentType("application/json").content(payload)).andExpect(status().isForbidden());
        mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(payload)).andExpect(status().isOk()).andExpect(jsonPath("$.targetRole").value("AI/ML Engineer")).andExpect(jsonPath("$.status").value("READY")).andExpect(jsonPath("$.declaredCoverage").value(11)).andExpect(jsonPath("$.resumeTermCoverage").value(17)).andExpect(jsonPath("$.currentSkills[0]").value("Java")).andExpect(jsonPath("$.resumeReview.roleMentions[0]").value("Python")).andExpect(jsonPath("$.email").doesNotExist()).andExpect(jsonPath("$.targetCompany").doesNotExist()).andExpect(jsonPath("$.customRequirements").doesNotExist()).andExpect(jsonPath("$.hiringProbability").doesNotExist());
        assertEquals("Backend Developer",profileMap.get(A).getDreamRole());assertEquals(List.of("Java","SQL"),profileMap.get(A).getSkills());
        mvc.perform(post(endpoint).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(payload)).andExpect(status().isOk()).andExpect(jsonPath("$.declaredCoverage").value(32)).andExpect(jsonPath("$.resumeTermCoverage").doesNotExist()).andExpect(jsonPath("$.resumeReview.status").value("RESUME_REQUIRED"));
        String other=mapper.writeValueAsString(Map.of("targetRole","Backend Developer"));
        mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(other)).andExpect(status().isOk()).andExpect(jsonPath("$.targetRole").value("Backend Engineer"));
        String unknown=mapper.writeValueAsString(Map.of("targetRole","Unreviewed fictional role"));
        mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(unknown)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UNSUPPORTED_ROLE")).andExpect(jsonPath("$.declaredCoverage").doesNotExist()).andExpect(jsonPath("$.resumeTermCoverage").doesNotExist()).andExpect(jsonPath("$.resumeReview.profileMentions[0]").value("SQL"));
        profileMap.get(B).setSkills(List.of());
        mvc.perform(post(endpoint).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(payload)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SKILLS_REQUIRED")).andExpect(jsonPath("$.declaredCoverage").doesNotExist());
        mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(mapper.writeValueAsString(Map.of("targetRole","x".repeat(101))))).andExpect(status().isBadRequest());
        verifyNoInteractions(gemini,jobProvider,publicEvidence);
    }

    private MvcResult guestPost(String api,Session s,Map<String,String> payload,int expected)throws Exception{
        return mvc.perform(post(api).session(s.cookie()).header("X-CSRF-TOKEN",s.csrf()).contentType("application/json").content(mapper.writeValueAsString(payload))).andExpect(status().is(expected)).andReturn();
    }
    private Session loginVerified(String email,String password)throws Exception{
        Session start=csrf(null);var result=guestPost("/api/auth/login",start,Map.of("email",email,"password",password),200);return csrf((MockHttpSession)result.getRequest().getSession(false));
    }
    @Test void verificationResetAndRevocationWithSyntheticMail() throws Exception {
        String email="fictional-"+UUID.randomUUID()+"@example.invalid", unknown="absent@example.invalid", newer="NewSyntheticPass123!", latest="AnotherSyntheticPass456!";
        when(accountMail.availableFor(email)).thenReturn(true);
        Session guest=csrf(null);
        String signup=guestPost("/api/auth/signup",guest,Map.of("email",email,"password",PASS),201).getResponse().getContentAsString();
        assertFalse(userMap.get(email).getIsEmailVerified());assertNotNull(userMap.get(email).getPassword());assertFalse(encoder.matches(PASS,userMap.get(email).getPassword()));String first=mailCodes.get(email+"|VERIFY");assertNotNull(first);
        assertFalse(signup.contains(first));assertNotEquals(first,tokenMap.get(email+"|VERIFY").digest());
        guestPost("/api/auth/login",guest,Map.of("email",email,"password",PASS),401);
        String duplicate=guestPost("/api/auth/signup",guest,Map.of("email",email,"password",PASS),201).getResponse().getContentAsString();assertEquals(signup,duplicate);
        String absent=guestPost("/api/auth/verification/request",guest,Map.of("email",unknown),200).getResponse().getContentAsString();
        String present=guestPost("/api/auth/verification/request",guest,Map.of("email",email),200).getResponse().getContentAsString();assertEquals(absent,present);
        String second=mailCodes.get(email+"|VERIFY");assertNotEquals(first,second);
        guestPost("/api/auth/verification/confirm",guest,Map.of("token",first,"newPassword",newer),400);
        var old=tokenMap.get(email+"|VERIFY");tokenMap.put(old.id(),new AccountToken(old.id(),old.email(),old.accountId(),old.purpose(),old.digest(),old.authVersion(),java.time.Instant.now().minusSeconds(1)));
        guestPost("/api/auth/verification/confirm",guest,Map.of("token",second,"newPassword",newer),400);
        guestPost("/api/auth/verification/request",guest,Map.of("email",email),200);String valid=mailCodes.get(email+"|VERIFY");
        mvc.perform(post("/api/auth/verification/confirm").session(guest.cookie()).contentType("application/json").content(mapper.writeValueAsString(Map.of("token",valid,"newPassword",newer)))).andExpect(status().isForbidden());
        guestPost("/api/auth/verification/confirm",guest,Map.of("token",valid,"newPassword",newer),200);
        assertTrue(userMap.get(email).getIsEmailVerified());assertEquals(1L,userMap.get(email).getAuthVersion());
        guest=csrf(null);guestPost("/api/auth/verification/confirm",guest,Map.of("token",valid,"newPassword",newer),400);
        guestPost("/api/auth/login",guest,Map.of("email",email,"password",PASS),401);
        Session a=loginVerified(email,newer),b=loginVerified(email,newer);
        String resetAbsent=guestPost("/api/auth/password/reset/request",guest,Map.of("email",unknown),200).getResponse().getContentAsString();
        String resetPresent=guestPost("/api/auth/password/reset/request",guest,Map.of("email",email),200).getResponse().getContentAsString();assertEquals(resetAbsent,resetPresent);
        String resetCode=mailCodes.get(email+"|RESET");
        guestPost("/api/auth/verification/confirm",guest,Map.of("token",resetCode,"newPassword",latest),400);
        guestPost("/api/auth/password/reset/confirm",guest,Map.of("token",resetCode,"newPassword",latest),200);
        mvc.perform(get("/api/auth/me").session(a.cookie())).andExpect(status().isUnauthorized());mvc.perform(get("/api/student-profile/"+email).session(b.cookie())).andExpect(status().isUnauthorized());
        guest=csrf(null);guestPost("/api/auth/password/reset/confirm",guest,Map.of("token",resetCode,"newPassword",latest),400);
        Session current=loginVerified(email,latest),other=loginVerified(email,latest);
        guestPost("/api/auth/password/change",current,Map.of("currentPassword","wrong","newPassword",PASS),400);
        guestPost("/api/auth/password/change",current,Map.of("currentPassword",latest,"newPassword",PASS),200);
        mvc.perform(get("/api/auth/me").session(other.cookie())).andExpect(status().isUnauthorized());
        Session finalSession=loginVerified(email,PASS);
        mvc.perform(get("/api/auth/me").session(finalSession.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.emailVerified").value(true));
    }

    @Test void localBypassIsExplicitAndRateControlsAreDurableInterface(){
        User fake=User.builder().email("student@example.test").isEmailVerified(false).build();
        assertFalse(new LocalAccountPolicy("127.0.0.1",false,"").permits(fake));
        var local=new LocalAccountPolicy("127.0.0.1",true,"dev@example.invalid");
        assertTrue(local.permits(fake));assertFalse(Boolean.TRUE.equals(fake.getIsEmailVerified()));
        assertTrue(local.isLocalTestAccount("a@example.com"));assertTrue(local.isLocalTestAccount("dev@example.invalid"));
        assertFalse(local.isLocalTestAccount("other@example.invalid"));assertThrows(IllegalStateException.class,()->new LocalAccountPolicy("0.0.0.0",true,""));
        AuthRateStore durable=mock(AuthRateStore.class);var limiter=new AttemptLimiter(durable);
        limiter.check("student@example.test","192.0.2.1");
        verify(durable).reserve("login-signup|remote:192.0.2.1",30,java.time.Duration.ofMinutes(10));
        verify(durable).reserve("login-signup|account:student@example.test",8,java.time.Duration.ofMinutes(10));
        limiter.emailAction("verify","student@example.test","192.0.2.1");
        verify(durable).reserve("mail-verify|account:student@example.test",4,java.time.Duration.ofHours(1));
        limiter.tokenAction("reset","192.0.2.1");
        verify(durable).reserve("token-reset|remote:192.0.2.1",20,java.time.Duration.ofMinutes(10));
    }

    @Test void accountIncarnationAndPrivacyBoundary() throws Exception {
        when(accountMail.availableFor(A)).thenReturn(true);
        Session a=registerAndLogin(A);
        String oldCode=mailCodes.get(A+"|VERIFY");assertNotNull(oldCode);
        mvc.perform(get("/api/privacy/export")).andExpect(status().isUnauthorized());
        when(privacy.export(A)).thenReturn(Map.of("scope","synthetic"));
        mvc.perform(get("/api/privacy/export").session(a.cookie())).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"));
        verify(privacy).export(A);
        mvc.perform(post("/api/privacy/erase").session(a.cookie()).contentType("application/json").content("{}")).andExpect(status().isForbidden());
        verify(privacy,never()).erase(any(),any(),any());
        var replacement=User.builder().id("new-account-incarnation").email(A).isActive(true).isEmailVerified(false).authVersion(0L).build();
        userMap.put(A,replacement);
        mvc.perform(get("/api/auth/me").session(a.cookie())).andExpect(status().isUnauthorized());
        guestPost("/api/auth/verification/confirm",csrf(null),Map.of("token",oldCode,"newPassword",PASS),400);
    }
    @Test void pendingErasureClearsSession() throws Exception {
        Session a=registerAndLogin(A);
        when(privacy.erase(A,PASS,"DELETE MY ACCOUNT")).thenReturn(false);
        mvc.perform(post("/api/privacy/erase").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json")
          .content(mapper.writeValueAsString(Map.of("currentPassword",PASS,"confirmation","DELETE MY ACCOUNT","email",B))))
          .andExpect(status().isAccepted()).andExpect(jsonPath("$.status").value("PENDING_LOCAL_ERASURE"));
        verify(privacy).erase(A,PASS,"DELETE MY ACCOUNT");
        assertTrue(a.cookie().isInvalid());
    }

    @Test void serialGateDrainsInFlightApiBeforeErasure() throws Exception {
        Session a=registerAndLogin(A);Session b=registerAndLogin(B);
        var inFlight=new java.util.concurrent.CountDownLatch(1);
        var release=new java.util.concurrent.CountDownLatch(1);
        var attempted=new java.util.concurrent.CountDownLatch(1);
        var entered=new java.util.concurrent.CountDownLatch(1);
        when(privacy.export(A)).thenAnswer(i->{inFlight.countDown();if(!release.await(5,java.util.concurrent.TimeUnit.SECONDS))throw new AssertionError("gate test timed out");return Map.of("scope","synthetic");});
        when(privacy.erase(B,PASS,"DELETE MY ACCOUNT")).thenAnswer(i->{entered.countDown();return true;});
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var first=pool.submit(()->mvc.perform(get("/api/privacy/export").session(a.cookie())).andExpect(status().isOk()));
            assertTrue(inFlight.await(5,java.util.concurrent.TimeUnit.SECONDS));
            String body=mapper.writeValueAsString(Map.of("currentPassword",PASS,"confirmation","DELETE MY ACCOUNT"));
            var second=pool.submit(()->{attempted.countDown();return mvc.perform(post("/api/privacy/erase").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(body)).andExpect(status().isOk());});
            assertTrue(attempted.await(5,java.util.concurrent.TimeUnit.SECONDS));
            assertFalse(entered.await(200,java.util.concurrent.TimeUnit.MILLISECONDS));
            release.countDown();
            first.get(5,java.util.concurrent.TimeUnit.SECONDS);second.get(5,java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(0L,entered.getCount());
        }finally{release.countDown();pool.shutdownNow();}
    }

    @Test void inputValidationRejectsMalformedJsonAndFormatsBeforeAnyMutation() throws Exception {
        Session owner=registerAndLogin(A);
        String profile="/api/student-profile",portfolio="/api/portfolio/me",tracker="/api/applications";
        String[] malformedProfile={
            "{\"fullName\":\"Synthetic\",\"weeklyHours\":2.7}",
            "{\"fullName\":\"Synthetic\",\"skills\":[123]}",
            "{\"fullName\":\"Synthetic\",\"phoneNumber\":\"+++\"}",
            "{\"fullName\":\"Synthetic\",\"phoneNumber\":1234567890}",
            "{\"fullName\":\"Synthetic\",\"phoneNumber\":\"0000000000\"}",
            "{\"fullName\":\"Synthetic\",\"graduationYear\":2101}",
            "{\"fullName\":\"Synthetic\",\"currentYear\":\"9th Year\"}",
            "{\"fullName\":\"Synthetic\",\"exploring\":\"true\"}",
            "{\"fullName\":\"Synthetic\",\"skills\":[\"Java\",\"java\"]}"
        };
        for(String body:malformedProfile)mvc.perform(post(profile).session(owner.cookie()).header("X-CSRF-TOKEN",owner.csrf()).contentType("application/json").content(body)).andExpect(status().isBadRequest());
        assertFalse(profileMap.containsKey(A));
        mvc.perform(post(portfolio).session(owner.cookie()).header("X-CSRF-TOKEN",owner.csrf()).contentType("application/json")
             .content("{\"projectName\":\"Synthetic\",\"status\":\"PLANNED\",\"githubUrl\":\"https://github.com/owner/repo/issues\"}")).andExpect(status().isBadRequest());
        mvc.perform(post(portfolio).session(owner.cookie()).header("X-CSRF-TOKEN",owner.csrf()).contentType("application/json")
             .content("{\"projectName\":\"Synthetic\",\"status\":\"PLANNED\",\"techStack\":[123]}")).andExpect(status().isBadRequest());
        mvc.perform(post(tracker).session(owner.cookie()).header("X-CSRF-TOKEN",owner.csrf()).contentType("application/json")
             .content("{\"company\":\"Synthetic\",\"role\":\"Developer\",\"status\":\"SAVED\",\"applicationDate\":20271203}")).andExpect(status().isBadRequest());
        mvc.perform(post(tracker).session(owner.cookie()).header("X-CSRF-TOKEN",owner.csrf()).contentType("application/json")
             .content("{\"company\":\"Synthetic\",\"role\":\"Developer\",\"status\":\"SAVED\",\"listingUrl\":\"http://example.test/apply\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/project-evidence/analyze").session(owner.cookie()).header("X-CSRF-TOKEN",owner.csrf()).contentType("application/json")
             .content("{\"repositoryUrl\":\"https://github.com/fakeowner/fakerepo\",\"inspectArchive\":\"true\"}")).andExpect(status().isBadRequest());
        mvc.perform(post(tracker).session(owner.cookie()).header("X-CSRF-TOKEN",owner.csrf()).contentType("application/json")
             .content("{\"company\":\"...\",\"role\":\"Developer\",\"status\":\"SAVED\"}")).andExpect(status().isBadRequest());
        mvc.perform(post(tracker).session(owner.cookie()).header("X-CSRF-TOKEN",owner.csrf()).contentType("application/json")
             .content("{\"company\":\"Synthetic\",\"role\":\"---\",\"status\":\"SAVED\"}")).andExpect(status().isBadRequest());
        assertTrue(projectMap.isEmpty());assertTrue(appMap.isEmpty());verifyNoInteractions(publicEvidence,jobProvider);
        // Normal optional blanks and declared +91 phone remain valid.
        mvc.perform(post(profile).session(owner.cookie()).header("X-CSRF-TOKEN",owner.csrf()).contentType("application/json")
             .content("{\"fullName\":\"Synthetic Student\",\"phoneNumber\":\"+91 98765-43210\",\"weeklyHours\":0,\"skills\":[]}")).andExpect(status().isOk());
        assertTrue(profileMap.containsKey(A));
    }
}

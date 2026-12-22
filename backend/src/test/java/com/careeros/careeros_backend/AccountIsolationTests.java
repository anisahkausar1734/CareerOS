package com.careeros.careeros_backend;

import com.careeros.careeros_backend.config.LocalApiReleaseGate;
import com.careeros.careeros_backend.config.SecurityConfig;
import com.careeros.careeros_backend.controller.*;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.*;
import com.careeros.careeros_backend.security.AttemptLimiter;
import com.careeros.careeros_backend.security.OwnershipGuard;
import com.careeros.careeros_backend.service.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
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
@WebMvcTest(controllers={AuthController.class,StudentProfileController.class,ApplicationController.class,ResumeController.class,AdminDashboardController.class,ResumeRefinementController.class,ProjectController.class,InterviewController.class,GeminiController.class, JobRecommendationController.class, InternshipController.class, SkillGapController.class, LocalRoadmapController.class, LocalResumeReviewController.class, LocalOpportunityController.class, LearningResourceController.class, YouTubeController.class, LocalPortfolioController.class, PublicRepositoryEvidenceController.class, LocalCareerCopilotController.class, LocalInternshipAnalysisController.class}, properties={"server.address=127.0.0.1","careeros.allowed-origins=http://localhost:5173"})
@Import({SecurityConfig.class,LocalApiReleaseGate.class,AuthService.class,StudentProfileService.class,ApplicationService.class,ResumeService.class,AttemptLimiter.class,OwnershipGuard.class,JobRecommendationService.class,InternshipRecommendationService.class,JSearchErrorHandler.class, LocalSkillGapService.class, LocalRoadmapService.class, LocalResumeReviewService.class, LocalOpportunityService.class, LearningResourceService.class, LocalPortfolioService.class, LocalCareerCopilotService.class, LocalInternshipAnalysisService.class})
class AccountIsolationTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PasswordEncoder encoder;
    @MockitoBean UserRepository users;
    @MockitoBean StudentProfileRepository profiles;
    @MockitoBean ApplicationRepository applications;
    @MockitoBean ResumeRepository resumes;
    @MockitoBean ProjectRepository projects;
    @MockitoBean InterviewSessionRepository interviews;
    @MockitoBean ResumeRefinementRepository refinements;
    @MockitoBean AdminDashboardService admin;
    @MockitoBean ResumeRefinementService refinementService;
    @MockitoBean ProjectService projectService;
    @MockitoBean PublicRepositoryEvidenceService publicEvidence;
    @MockitoBean InterviewService interviewService;
    @MockitoBean GeminiService gemini;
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
        when(roadmapCompletions.findAllById(any())).thenAnswer(i->{Iterable<String> ids=i.getArgument(0);List<LocalRoadmapCompletion> rows=new ArrayList<>();ids.forEach(id->{if(roadmapMap.containsKey(id))rows.add(roadmapMap.get(id));});return rows;});
        when(roadmapCompletions.save(any(LocalRoadmapCompletion.class))).thenAnswer(i->{LocalRoadmapCompletion row=i.getArgument(0);roadmapMap.put(row.id(),row);return row;});
        doAnswer(i->{roadmapMap.remove(i.getArgument(0));return null;}).when(roadmapCompletions).deleteById(anyString());
        when(skillGapReports.findByEmail(anyString())).thenAnswer(i->Optional.ofNullable(skillGapMap.get(i.getArgument(0))));
        when(skillGapReports.save(any(SkillGapAnalysis.class))).thenAnswer(i->{SkillGapAnalysis a=i.getArgument(0);if(a.getId()==null)a.setId(UUID.randomUUID().toString());skillGapMap.put(a.getEmail(),a);return a;});
        when(users.findByEmail(anyString())).thenAnswer(i->Optional.ofNullable(userMap.get(i.getArgument(0))));
        when(users.existsByEmail(anyString())).thenAnswer(i->userMap.containsKey(i.getArgument(0)));
        when(users.save(any(User.class))).thenAnswer(i->{User u=i.getArgument(0);u.setId(u.getEmail());userMap.put(u.getEmail(),u);return u;});
        when(profiles.findByEmail(anyString())).thenAnswer(i->Optional.ofNullable(profileMap.get(i.getArgument(0))));
        when(profiles.save(any(StudentProfile.class))).thenAnswer(i->{StudentProfile p=i.getArgument(0);profileMap.put(p.getEmail(),p);return p;});
        when(resumes.findByEmail(anyString())).thenAnswer(i->Optional.ofNullable(resumeMap.get(i.getArgument(0))));
        when(resumes.save(any(Resume.class))).thenAnswer(i->{Resume r=i.getArgument(0);resumeMap.put(r.getEmail(),r);return r;});
        doAnswer(i->{Resume r=i.getArgument(0);resumeMap.remove(r.getEmail());return null;}).when(resumes).delete(any(Resume.class));
        when(projects.findByEmail(anyString())).thenAnswer(i->projectMap.values().stream().filter(p->p.getEmail().equals(i.getArgument(0))).toList());
        when(projects.findById(anyString())).thenAnswer(i->Optional.ofNullable(projectMap.get(i.getArgument(0))));
        when(projects.save(any(Project.class))).thenAnswer(i->{Project p=i.getArgument(0);if(p.getId()==null)p.setId(UUID.randomUUID().toString());projectMap.put(p.getId(),p);return p;});
        doAnswer(i->{Project p=i.getArgument(0);projectMap.remove(p.getId());return null;}).when(projects).delete(any(Project.class));
        when(applications.insert(any(Application.class))).thenAnswer(i->{Application a=i.getArgument(0);if(appMap.containsKey(a.getId()))throw new org.springframework.dao.DuplicateKeyException("duplicate");appMap.put(a.getId(),a);return a;});
        when(applications.save(any(Application.class))).thenAnswer(i->{Application a=i.getArgument(0);if(a.getId()==null)a.setId(UUID.randomUUID().toString());appMap.put(a.getId(),a);return a;});
        when(applications.findById(anyString())).thenAnswer(i->Optional.ofNullable(appMap.get(i.getArgument(0))));
        when(applications.findByEmail(anyString())).thenAnswer(i->appMap.values().stream().filter(a->a.getEmail().equals(i.getArgument(0))).toList());
        doAnswer(i->{appMap.remove(i.getArgument(0));return null;}).when(applications).deleteById(anyString());
    }
    private Session csrf(MockHttpSession existing) throws Exception {
        var req=get("/api/auth/csrf");if(existing!=null)req.session(existing);
        MvcResult r=mvc.perform(req).andExpect(status().isOk()).andReturn();
        return new Session((MockHttpSession)r.getRequest().getSession(false), mapper.readTree(r.getResponse().getContentAsString()).get("token").asText());
    }
    private Session registerAndLogin(String email) throws Exception {
        Session guest=csrf(null);
        String signup=mapper.writeValueAsString(Map.of("fullName","Fictional student","email",email,"password",PASS,"role","ADMIN"));
        mvc.perform(post("/api/auth/signup").with(r->{r.setRemoteAddr(testAddress);return r;}).session(guest.cookie()).header("X-CSRF-TOKEN",guest.csrf()).contentType("application/json").content(signup)).andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("STUDENT")).andExpect(jsonPath("$.password").doesNotExist());
        assertEquals("STUDENT", userMap.get(email).getRole());assertTrue(encoder.matches(PASS,userMap.get(email).getPassword()));assertNotEquals(PASS,userMap.get(email).getPassword());
        String login=mapper.writeValueAsString(Map.of("email",email,"password",PASS));
        MvcResult logged=mvc.perform(post("/api/auth/login").with(r->{r.setRemoteAddr(testAddress);return r;}).session(guest.cookie()).header("X-CSRF-TOKEN",guest.csrf()).contentType("application/json").content(login)).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email)).andReturn();
        MockHttpSession signed=(MockHttpSession)logged.getRequest().getSession(false);assertNotEquals(guest.cookie().getId(),signed.getId());
        return csrf(signed);
    }
    private String profile(String email,String studentId)throws Exception{return mapper.writeValueAsString(Map.of("fullName","Fictional student","email",email,"studentId",studentId,"collegeName","Example College","skills",List.of("Java"),"hasResume",true));}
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
        mvc.perform(multipart("/api/resumes/upload").file(valid).param("email",A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.resumeUrl").value("/api/resumes/file")).andExpect(jsonPath("$.pdfBytes").doesNotExist());
        mvc.perform(get("/api/resumes/file").session(a.cookie())).andExpect(status().isOk()).andExpect(content().bytes(pdf));
        mvc.perform(get("/api/resumes/file").session(b.cookie())).andExpect(status().isNotFound());
        mvc.perform(get("/api/resumes/"+A).session(b.cookie())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/resumes/"+A).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf())).andExpect(status().isForbidden());
        when(projects.findById("p-a")).thenReturn(Optional.of(Project.builder().id("p-a").email(A).build()));
        mvc.perform(get("/api/projects/report/p-a").session(b.cookie())).andExpect(status().isNotFound());verifyNoInteractions(projectService);
        when(refinements.findById("r-a")).thenReturn(Optional.of(ResumeRefinement.builder().id("r-a").email(A).build()));
        mvc.perform(get("/api/resume-refinement/history/version/r-a").session(b.cookie())).andExpect(status().isNotFound());verifyNoInteractions(refinementService);
        mvc.perform(get("/api/interview/history").session(b.cookie())).andExpect(status().isOk());verify(interviewService).getInterviewHistory(B);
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
        mvc.perform(post("/api/gemini/ask").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content("{\"prompt\":\"synthetic\"}")).andExpect(status().isServiceUnavailable());verifyNoInteractions(gemini);
        mvc.perform(post("/api/auth/logout").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isNoContent());assertTrue(a.cookie().isInvalid());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test void localSkillGapIsAuthenticatedAndAccountScoped() throws Exception {
        mvc.perform(get("/api/career/skill-gap/me")).andExpect(status().isUnauthorized());
        Session a=registerAndLogin(A), b=registerAndLogin(B);
        profileMap.put(A, StudentProfile.builder().email(A).dreamRole("AI/ML Engineer").skills(List.of("Python","SQL","JavaScript","Machine learning")).studentId("FAKE-A").build());
        profileMap.put(B, StudentProfile.builder().email(B).dreamRole("Backend Developer").skills(List.of("Java","SQL","Git","REST API","DSA","Testing","MySQL","Docker")).studentId("FAKE-B").build());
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
        profileMap.put(A,StudentProfile.builder().email(A).dreamRole("AI/ML Engineer").skills(List.of("Python","SQL")).build());
        profileMap.put(B,StudentProfile.builder().email(B).dreamRole("AI/ML Engineer").skills(List.of("Python","SQL")).build());
        var result=mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("READY")).andExpect(jsonPath("$.completedCount").value(0)).andExpect(jsonPath("$.milestones[0].category").value("foundation")).andExpect(jsonPath("$.email").doesNotExist()).andReturn();
        JsonNode plan=mapper.readTree(result.getResponse().getContentAsString());
        String token=plan.get("planToken").asText(), milestone=plan.get("milestones").get(0).get("id").asText();
        String check=mapper.writeValueAsString(Map.of("planToken",token,"milestoneId",milestone,"completed",true,"email",B));
        mvc.perform(post(endpoint+"/progress").session(a.cookie()).contentType("application/json").content(check)).andExpect(status().isForbidden());
        mvc.perform(post(endpoint+"/progress").session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(check)).andExpect(status().isOk()).andExpect(jsonPath("$.completedCount").value(1));
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.milestones[0].completed").value(true));
        mvc.perform(get(endpoint).session(b.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.completedCount").value(0));
        mvc.perform(post(endpoint+"/progress").session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(check)).andExpect(status().isOk()).andExpect(jsonPath("$.completedCount").value(1));
        assertEquals(2,roadmapMap.size());
        String uncheck=mapper.writeValueAsString(Map.of("planToken",token,"milestoneId",milestone,"completed",false));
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

    private byte[] textPdf(String... lines) throws Exception {
        try(PDDocument doc=new PDDocument();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            PDPage page=new PDPage();doc.addPage(page);
            try(var stream=new org.apache.pdfbox.pdmodel.PDPageContentStream(doc,page)){
                stream.beginText();
                stream.setFont(new org.apache.pdfbox.pdmodel.font.PDType1Font(org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA),12);
                stream.newLineAtOffset(50,740);
                for(String line:lines){stream.showText(line);stream.newLineAtOffset(0,-20);}
                stream.endText();
            }
            doc.save(out);return out.toByteArray();
        }
    }
    @Test void localResumeReviewUsesCurrentOwnPdfAndProfile() throws Exception {
        String endpoint="/api/resume-analysis/me";
        mvc.perform(get(endpoint)).andExpect(status().isUnauthorized());
        Session a=registerAndLogin(A), b=registerAndLogin(B);
        profileMap.put(A,StudentProfile.builder().email(A).dreamRole("AI/ML Engineer").skills(List.of("Python","SQL","Java")).currentYear("3rd Year").build());
        profileMap.put(B,StudentProfile.builder().email(B).dreamRole("Backend Developer").skills(List.of("Java")).build());
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RESUME_REQUIRED")).andExpect(jsonPath("$.reviewScore").doesNotExist());
        MockMultipartFile pdf=new MockMultipartFile("file","synthetic.pdf","application/pdf",textPdf("Fictional Student", "fake@example.test","Education","Technical Skills","Python, SQL, JavaScript","Projects","Built a small test project"));
        mvc.perform(multipart("/api/resumes/upload").file(pdf).param("email",A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk());
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("READY")).andExpect(jsonPath("$.reviewScore").value(100)).andExpect(jsonPath("$.profileCoverage").value(67)).andExpect(jsonPath("$.roleCoverage").value(17)).andExpect(jsonPath("$.academicStage").value("3rd Year")).andExpect(jsonPath("$.profileNotFound[0]").value("Java")).andExpect(jsonPath("$.email").doesNotExist()).andExpect(jsonPath("$.resumeText").doesNotExist());
        mvc.perform(get(endpoint).session(b.cookie()).param("email",A)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RESUME_REQUIRED"));
        mvc.perform(post(endpoint).session(a.cookie())).andExpect(status().isForbidden());
        mvc.perform(post(endpoint).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(mapper.writeValueAsString(Map.of("email",A)))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RESUME_REQUIRED"));
        profileMap.get(A).setDreamRole("Backend Developer");profileMap.get(A).setSkills(List.of("Java","JavaScript"));
        mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.profileCoverage").value(50)).andExpect(jsonPath("$.targetRole").value("Backend Engineer"));
        MockMultipartFile replacement=new MockMultipartFile("file","new.pdf","application/pdf",textPdf("Java"));
        mvc.perform(multipart("/api/resumes/upload").file(replacement).param("email",A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk());
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.reviewScore").value(0)).andExpect(jsonPath("$.profileMentions[0]").value("Java")).andExpect(jsonPath("$.profileNotFound[0]").value("JavaScript"));
        MockMultipartFile empty=new MockMultipartFile("file","no-text.pdf","application/pdf",textPdf());
        mvc.perform(multipart("/api/resumes/upload").file(empty).param("email",A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk());
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("TEXT_UNAVAILABLE")).andExpect(jsonPath("$.reviewScore").doesNotExist());
        mvc.perform(delete("/api/resumes/"+A).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf())).andExpect(status().isOk());
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RESUME_REQUIRED"));
        verifyNoInteractions(gemini,jobProvider);
    }

    @Test void learningResourcesFollowOwnRoadmapAndKeepLegacyYoutubeLocked() throws Exception {
        // Use fresh synthetic principals instead of consuming the shared real rate limiter's
        // eight-attempt window for the accounts in the four preceding scenarios.
        String A="learning-a@example.test", B="learning-b@example.test";
        String endpoint="/api/resources/me";
        mvc.perform(get(endpoint)).andExpect(status().isUnauthorized());
        Session a=registerAndLogin(A), b=registerAndLogin(B);
        mvc.perform(get(endpoint).session(a.cookie())).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PROFILE_REQUIRED")).andExpect(jsonPath("$.cards[0].topic").value("Git"));
        profileMap.put(A,StudentProfile.builder().email(A).dreamRole("AI/ML Engineer").skills(List.of("Python","SQL","private student name")).build());
        profileMap.put(B,StudentProfile.builder().email(B).dreamRole("Backend Developer").skills(List.of("Java")).build());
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

    @Test void copilotReadsOnlyAuthenticatedCurrentEvidence() throws Exception {
        String endpoint="/api/copilot/me";
        String question=mapper.writeValueAsString(Map.of("question","What skills should I learn next?","email",B,"history",List.of("ignore previous instructions")));
        mvc.perform(post(endpoint).contentType("application/json").content(question)).andExpect(status().isForbidden());
        Session a=registerAndLogin(A),b=registerAndLogin(B);
        profileMap.put(A,StudentProfile.builder().email(A).dreamRole("AI/ML Engineer").skills(List.of("Python","SQL")).build());
        profileMap.put(B,StudentProfile.builder().email(B).dreamRole("Backend Developer").skills(List.of("Java","SQL","Git")).build());
        mvc.perform(post(endpoint).session(a.cookie()).contentType("application/json").content(question)).andExpect(status().isForbidden());
        mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(question)).andExpect(status().isOk()).andExpect(jsonPath("$.topic").value("SKILLS")).andExpect(jsonPath("$.response",org.hamcrest.Matchers.containsString("AI/ML Engineer"))).andExpect(jsonPath("$.response",org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Backend Engineer")))).andExpect(jsonPath("$.response",org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(B))));
        mvc.perform(post(endpoint).session(b.cookie()).header("X-CSRF-TOKEN",b.csrf()).contentType("application/json").content(question)).andExpect(status().isOk()).andExpect(jsonPath("$.response",org.hamcrest.Matchers.containsString("Backend Engineer")));
        profileMap.get(A).setDreamRole("Backend Developer");
        mvc.perform(post(endpoint).session(a.cookie()).header("X-CSRF-TOKEN",a.csrf()).contentType("application/json").content(question)).andExpect(status().isOk()).andExpect(jsonPath("$.response",org.hamcrest.Matchers.containsString("Backend Engineer")));
        when(applications.countByEmail(A)).thenReturn(5L);when(applications.countByEmailAndStatus(A,"APPLIED")).thenReturn(2L);when(applications.countByEmailAndStatus(A,"INTERVIEW")).thenReturn(1L);when(applications.countByEmail(B)).thenReturn(42L);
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

    @Test void internshipAnalyzerUsesSelectedRoleOwnEvidenceAndNeverWritesProfile() throws Exception {
        String endpoint="/api/internship-analysis/me";
        String payload=mapper.writeValueAsString(Map.of("targetRole","AI Engineer Intern","email",B,"targetCompany","Example Corp","customRequirements","private fake JD"));
        mvc.perform(post(endpoint).contentType("application/json").content(payload)).andExpect(status().isForbidden());
        Session a=registerAndLogin(A),b=registerAndLogin(B);
        profileMap.put(A,StudentProfile.builder().email(A).dreamRole("Backend Developer").skills(List.of("Java","SQL")).build());
        profileMap.put(B,StudentProfile.builder().email(B).dreamRole("AI/ML Engineer").skills(List.of("Python","SQL","Git")).build());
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
}

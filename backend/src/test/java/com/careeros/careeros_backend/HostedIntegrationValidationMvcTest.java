package com.careeros.careeros_backend;
import com.careeros.careeros_backend.config.*;
import com.careeros.careeros_backend.controller.*;
import com.careeros.careeros_backend.dto.*;
import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.*;
import com.careeros.careeros_backend.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.DynamicPropertyRegistry;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers={AuthController.class,JobRecommendationController.class,InternshipController.class,StudentProfileController.class,HostedValidationController.class},
 properties={
 "careeros.ai.enabled=false","JSEARCH_FREE_PLAN_CONFIRMED=false",
 "server.address=0.0.0.0","server.forward-headers-strategy=none","server.servlet.session.cookie.secure=true","server.servlet.session.cookie.http-only=true","server.servlet.session.cookie.same-site=lax",
 "careeros.hosted-pilot.enabled=true","careeros.hosted-pilot.synthetic-ack=true","careeros.hosted-pilot.origin=https://validation-fixture.onrender.com","RENDER_EXTERNAL_URL=https://validation-fixture.onrender.com","careeros.hosted-pilot.emails=pilot@example.test",
 "careeros.hosted-validation.mode=integration","careeros.hosted-validation.provider=jsearch","careeros.hosted-validation.operator-ack=true","careeros.hosted-validation.exclusive-runtime-ack=true","careeros.hosted-validation.ledger-handover-ack=true","careeros.ops.admission-enabled=true",
 "careeros.release.mode=hosted-integration-validation","careeros.mail-validation.enabled=false",
 "spring.data.mongodb.uri=mongodb+srv://fixture:synthetic@cluster.example.mongodb.net/careeros_hosted_synthetic_validation_fixture?tls=true&timeoutms=5000",
 "spring.mongodb.uri=mongodb+srv://fixture:synthetic@cluster.example.mongodb.net/careeros_hosted_synthetic_validation_fixture?tls=true&timeoutms=5000"})
@ActiveProfiles({"hosted-pilot","hosted-integration-validation"})
@Import({SecurityConfig.class,LocalApiReleaseGate.class,HostedPilotMethodGate.class,HostedValidationBodyGate.class,AuthService.class,AttemptLimiter.class,LocalAccountPolicy.class,AuthSessionGuard.class})
class HostedIntegrationValidationMvcTest {
 @Autowired MockMvc mvc;@Autowired ObjectMapper mapper;@Autowired PasswordEncoder encoder;
 @MockitoBean UserRepository users;@MockitoBean AccountActionsService mail;@MockitoBean AuthRateStore rate;
 @MockitoBean StudentProfileService profiles;@MockitoBean LocalOpportunityService opportunities;
 private static final String ACCESS="a10b29cd".repeat(8),EMAIL="pilot@example.test",PASSWORD="SyntheticPass123!";
 @DynamicPropertySource static void validation(DynamicPropertyRegistry registry){
  registry.add("careeros.hosted-validation.expires-at",()->Instant.now().truncatedTo(java.time.temporal.ChronoUnit.HOURS).plusSeconds(3600).toString());
  registry.add("careeros.hosted-validation.access-sha256",()->{try{return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(ACCESS.getBytes(java.nio.charset.StandardCharsets.US_ASCII)));}catch(Exception e){throw new AssertionError(e);}});
 }
 private static MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder r){return r.header("Host","validation-fixture.onrender.com").header("Origin","https://validation-fixture.onrender.com").header("X-CareerOS-Validation-Access",ACCESS);}
 record Session(MockHttpSession session,String csrf){}
 Session csrf(MockHttpSession prior)throws Exception{
  var r=authorized(get("/api/auth/csrf"));if(prior!=null)r.session(prior);
  var result=mvc.perform(r).andExpect(status().isOk()).andReturn();return new Session((MockHttpSession)result.getRequest().getSession(false),mapper.readTree(result.getResponse().getContentAsString()).get("token").asText());
 }
 String payload(Map<String,String> values){return mapper.writeValueAsString(values);}
 @Test void exactFixtureRequiresBothOperatorAndVerifiedAccountThenOnlyPermitsChosenProvider()throws Exception{
  User user=User.builder().id("fixture-owner").email(EMAIL).fullName("Fictional").role("STUDENT").isActive(true).isEmailVerified(true).authVersion(1L).password(encoder.encode(PASSWORD)).build();
  when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user));when(users.findById("fixture-owner")).thenReturn(Optional.of(user));
  when(opportunities.search(eq(EMAIL),any(),eq(false))).thenReturn(JobRecommendationResponse.builder().targetRole("Software Engineer").jobs(List.of()).cacheHit(false).build());
  mvc.perform(authorized(get("/api/hosted-validation/capabilities"))).andExpect(status().isOk()).andExpect(jsonPath("$.provider").value("jsearch"));
  var guest=csrf(null);String fixed=payload(Map.of("role","Software Engineer","city","India"));
  mvc.perform(authorized(post("/api/jobs/search")).session(guest.session()).header("X-CSRF-TOKEN",guest.csrf()).contentType("application/json").content(fixed)).andExpect(status().isUnauthorized());
  mvc.perform(authorized(post("/api/auth/login")).session(guest.session()).header("X-CSRF-TOKEN",guest.csrf()).contentType("application/json").content(payload(Map.of("email","another@example.test","password",PASSWORD)))).andExpect(status().isForbidden());
  verifyNoInteractions(opportunities);
  var result=mvc.perform(authorized(post("/api/auth/login")).session(guest.session()).header("X-CSRF-TOKEN",guest.csrf()).contentType("application/json").content(payload(Map.of("email",EMAIL,"password",PASSWORD)))).andExpect(status().isOk()).andReturn();
  var signed=(MockHttpSession)result.getRequest().getSession(false);assertNotEquals(guest.session().getId(),signed.getId());var session=csrf(signed);
  mvc.perform(post("/api/jobs/search").header("Host","validation-fixture.onrender.com").header("Origin","https://validation-fixture.onrender.com").session(signed).header("X-CSRF-TOKEN",session.csrf()).contentType("application/json").content(fixed)).andExpect(status().isForbidden());
  mvc.perform(authorized(post("/api/jobs/search")).session(signed).contentType("application/json").content(fixed)).andExpect(status().isForbidden());
  mvc.perform(authorized(post("/api/jobs/search")).session(signed).header("X-CSRF-TOKEN",session.csrf()).contentType("application/json").content(payload(Map.of("role","Software Engineer","city","India","dreamCompany","Private name")))).andExpect(status().isForbidden());
  mvc.perform(authorized(post("/api/auth/signup")).session(signed).header("X-CSRF-TOKEN",session.csrf()).contentType("application/json").content("{}")).andExpect(status().isForbidden());
  mvc.perform(authorized(post("/api/ai/copilot/preview")).session(signed).header("X-CSRF-TOKEN",session.csrf()).contentType("application/json").content("{}")).andExpect(status().isForbidden());
  mvc.perform(authorized(get("/api/student-profile/"+EMAIL)).session(signed)).andExpect(status().isForbidden());
  verifyNoInteractions(opportunities,mail,profiles);
  mvc.perform(authorized(post("/api/jobs/search")).session(signed).header("X-CSRF-TOKEN",session.csrf()).contentType("application/json").content(fixed)).andExpect(status().isOk()).andExpect(jsonPath("$.targetRole").value("Software Engineer"));
  verify(opportunities,times(1)).search(eq(EMAIL),argThat(r->"India".equals(r.getCity())),eq(false));verifyNoInteractions(mail,profiles);
 }
}

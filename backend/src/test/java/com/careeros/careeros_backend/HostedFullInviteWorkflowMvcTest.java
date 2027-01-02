package com.careeros.careeros_backend;

import com.careeros.careeros_backend.config.*;
import com.careeros.careeros_backend.controller.*;
import com.careeros.careeros_backend.dto.*;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.bson.Document;
import com.mongodb.client.result.UpdateResult;
import com.careeros.careeros_backend.controller.StudentProfileController;
import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.model.AccountToken;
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
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers={AuthController.class,StudentProfileController.class,HostedBetaController.class,HostedBetaProfileController.class,PrivacyController.class},
 properties={
 "careeros.ai.enabled=false","JSEARCH_FREE_PLAN_CONFIRMED=false",
 "server.address=0.0.0.0","server.forward-headers-strategy=none","server.servlet.session.cookie.secure=true","server.servlet.session.cookie.http-only=true","server.servlet.session.cookie.same-site=lax",
 "careeros.hosted-pilot.enabled=true","careeros.hosted-pilot.synthetic-ack=false","careeros.hosted-pilot.origin=https://beta-fixture.onrender.com","RENDER_EXTERNAL_URL=https://beta-fixture.onrender.com","careeros.hosted-pilot.emails=",
 "careeros.beta.enabled=false","careeros.full-invite.enabled=true","careeros.full-invite.privacy-review-ack=true","careeros.full-invite.full-data-drill-ack=true","careeros.full-invite.deterministic-features-ack=true","careeros.full-invite.hosted-email-drill-ack=true","careeros.full-invite.operator-retention-ack=true","careeros.release.mode=hosted-invite-full","careeros.ops.admission-enabled=true","careeros.ops.preflight-on-start=true",
 "careeros.beta.operator-ack=true","careeros.beta.adults-only-ack=true","careeros.beta.privacy-ops-ack=true","careeros.beta.backup-drill-ack=true",
 "careeros.beta.mail.free-plan-ack=true","careeros.beta.mail.verified-sender-ack=true","careeros.beta.mail.privacy-settings-ack=true","careeros.beta.mail.exclusive-runtime-ack=true","careeros.beta.mail.ledger-handover-ack=true",
 "careeros.beta.contact=operator@fixture-college.edu","careeros.beta.mail.sender=sender@fixture-college.edu","careeros.beta.mail.api-key=fixture-no-network","careeros.mail-validation.enabled=false",
 "spring.data.mongodb.uri=mongodb+srv://fake:synthetic@cluster.example.mongodb.net/careeros_hosted_full_smoke?tls=true&w=majority&timeoutms=5000&serverselectiontimeoutms=5000&connecttimeoutms=5000&sockettimeoutms=5000",
 "spring.mongodb.uri=mongodb+srv://fake:synthetic@cluster.example.mongodb.net/careeros_hosted_full_smoke?tls=true&w=majority&timeoutms=5000&serverselectiontimeoutms=5000&connecttimeoutms=5000&sockettimeoutms=5000"})
@ActiveProfiles({"hosted-pilot","hosted-invite-full"})
@Import({SecurityConfig.class,LocalApiReleaseGate.class,HostedPilotMethodGate.class,HostedBetaBodyGate.class,HostedFullInviteBodyGate.class,AuthService.class,
 AccountActionsService.class,HostedBetaAccountService.class,AttemptLimiter.class,LocalAccountPolicy.class,AuthSessionGuard.class})
class HostedFullInviteWorkflowMvcTest {
 @Autowired MockMvc mvc; @Autowired ObjectMapper mapper; @Autowired PasswordEncoder encoder; @Autowired FullInviteStartupReadiness fullReady;
 @MockitoBean UserRepository users; @MockitoBean AccountTokenStore tokens;
 @MockitoBean AccountCredentialStore credentials; @MockitoBean AccountMailDelivery mail;
 @MockitoBean AuthRateStore rate; @MockitoBean StudentProfileService profiles; @MockitoBean LocalPrivacyService privacy; @MockitoBean MongoTemplate mongo;
 private static final String INVITE="a10b29cd".repeat(8);
 @org.springframework.test.context.DynamicPropertySource static void beta(org.springframework.test.context.DynamicPropertyRegistry registry){
  Instant now=Instant.now();registry.add("careeros.beta.starts-at",()->now.minusSeconds(60).toString());registry.add("careeros.beta.expires-at",()->now.plusSeconds(600).toString());
  registry.add("careeros.beta.invites",()->EMAIL+"="+com.careeros.careeros_backend.config.HostedBetaPolicyTest.digest(INVITE));
 }
 private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder authorized(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder r){return r.header("Host","beta-fixture.onrender.com").header("Origin","https://beta-fixture.onrender.com");}
 private static final String EMAIL="mailbox@fixture-college.edu",OTHER="other@fixture-college.edu",PASSWORD="SyntheticPass123!",NEXT="SyntheticPass456!";
 record Session(MockHttpSession session,String csrf){}
 private Session csrf(MockHttpSession session)throws Exception{
  var request=authorized(get("/api/auth/csrf"));if(session!=null)request.session(session);
  var result=mvc.perform(request).andExpect(status().isOk()).andReturn();
  return new Session((MockHttpSession)result.getRequest().getSession(false),mapper.readTree(result.getResponse().getContentAsString()).get("token").asText());
 }
 private String payload(Map<String,?> m)throws Exception{return mapper.writeValueAsString(m);}
 @Test void fullInviteOwnerProfileExportRecoverAndWithdraw()throws Exception{
  mvc.perform(authorized(get("/api/beta/status"))).andExpect(status().isServiceUnavailable());
  org.springframework.test.util.ReflectionTestUtils.invokeMethod(fullReady,"markReady");
  AtomicReference<User> user=new AtomicReference<>();
  Map<String,String> captured=new HashMap<>();Map<String,AccountToken> codes=new HashMap<>();
  when(users.existsByEmail(anyString())).thenAnswer(i->user.get()!=null&&EMAIL.equals(i.getArgument(0)));
  when(users.insert(any(User.class))).thenAnswer(i->{User u=i.getArgument(0);u.setId("fictional-account");user.set(u);return u;});
  when(users.findByEmail(anyString())).thenAnswer(i->EMAIL.equals(i.getArgument(0))?Optional.ofNullable(user.get()):Optional.empty());
  when(users.findById(anyString())).thenAnswer(i->"fictional-account".equals(i.getArgument(0))?Optional.ofNullable(user.get()):Optional.empty());
  Set<String> claims=new HashSet<>();when(mongo.insert(any(Document.class),eq("beta_invitation_claims"))).thenAnswer(i->{Document row=i.getArgument(0);if(!claims.add(row.getString("_id")))throw new org.springframework.dao.DuplicateKeyException("fixture");return row;});
  when(profiles.saveProfile(any(StudentProfileRequest.class))).thenReturn(StudentProfileResponse.builder().fullName("Beta student").email(EMAIL).skills(List.of("Python")).nextGoal("LEARN_SKILLS").nextGoals(List.of("LEARN_SKILLS","BUILD_PROJECTS")).build());
  when(privacy.exportFull(EMAIL)).thenReturn(Map.of("profile",Map.of("fullName","Beta student")));
  when(mongo.updateFirst(any(Query.class),any(Update.class),eq(User.class))).thenAnswer(i->{User u=user.get();u.setIsActive(false);u.setDeletionPending(true);u.setAuthVersion(u.getAuthVersion()+1);return UpdateResult.acknowledged(1,1L,null);});
  when(mail.availableFor(EMAIL)).thenReturn(true);
  doAnswer(i->{captured.put(i.getArgument(1),i.getArgument(2));return null;}).when(mail).send(eq(EMAIL),anyString(),anyString());
  doAnswer(i->{codes.put(i.getArgument(2),new AccountToken("fixture",i.getArgument(0),i.getArgument(1),i.getArgument(2),i.getArgument(3),i.getArgument(4),i.getArgument(5)));return null;}).when(tokens).issue(anyString(),anyString(),anyString(),anyString(),anyLong(),any());
  when(tokens.consume(anyString(),anyString(),any(),eq(Set.of(EMAIL)))).thenAnswer(i->{
   AccountToken t=codes.get(i.getArgument(0));if(t==null||!t.digest().equals(i.getArgument(1))||!t.expiresAt().isAfter(i.getArgument(2)))return Optional.empty();
   codes.remove(i.getArgument(0));return Optional.of(t);
  });
  when(credentials.replace(eq("fictional-account"),anyLong(),anyString(),anyBoolean())).thenAnswer(i->{
   User u=user.get();long previous=i.getArgument(1);if(AccountCredentialStore.version(u)!=previous)return false;
   u.setPassword(i.getArgument(2));u.setAuthVersion(previous+1);if(Boolean.TRUE.equals(i.getArgument(3)))u.setIsEmailVerified(true);return true;
  });
  var statusResult=mvc.perform(authorized(get("/api/beta/status"))).andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(true)).andExpect(jsonPath("$.release").value("full-invite")).andExpect(jsonPath("$.privacyVersion").value("full-v1")).andReturn();
  assertFalse(statusResult.getResponse().getContentAsString().contains(EMAIL));assertFalse(statusResult.getResponse().getContentAsString().contains(INVITE));
  Session first=csrf(null);
  String signup=payload(Map.of("email",EMAIL,"fullName","Beta student","adult",true,"privacyVersion","full-v1","inviteToken",INVITE));
  mvc.perform(authorized(post("/api/auth/signup")).session(first.session()).header("X-CSRF-TOKEN",first.csrf()).contentType("application/json").content(signup)).andExpect(status().isForbidden());
  mvc.perform(authorized(post("/api/beta/signup")).session(first.session()).contentType("application/json").content(signup)).andExpect(status().isForbidden());
  mvc.perform(authorized(post("/api/beta/signup")).session(first.session()).header("X-CSRF-TOKEN",first.csrf()).contentType("application/json").content(payload(Map.of("email",OTHER,"fullName","Beta student","adult",true,"privacyVersion","full-v1","inviteToken",INVITE)))).andExpect(status().isBadRequest());
  assertNull(user.get());verifyNoInteractions(mail);
  mvc.perform(authorized(post("/api/beta/signup")).session(first.session()).header("X-CSRF-TOKEN",first.csrf()).contentType("application/json").content(signup)).andExpect(status().isCreated());
  mvc.perform(authorized(post("/api/beta/signup")).session(first.session()).header("X-CSRF-TOKEN",first.csrf()).contentType("application/json").content(signup)).andExpect(status().isBadRequest());
  assertEquals("Beta student",user.get().getFullName());assertEquals("full-v1",user.get().getBetaPrivacyVersion());assertNotNull(user.get().getBetaConsentAt());
  assertFalse(Boolean.TRUE.equals(user.get().getIsEmailVerified()));
  assertNotNull(captured.get("VERIFY"));
  mvc.perform(authorized(post("/api/auth/verification/confirm")).session(first.session()).header("X-CSRF-TOKEN",first.csrf()).contentType("application/json").content(payload(Map.of("token",captured.get("VERIFY"),"newPassword",PASSWORD)))).andExpect(status().isOk());
  Session beforeLogin=csrf(null);
  MvcResult login=mvc.perform(authorized(post("/api/auth/login")).session(beforeLogin.session()).header("X-CSRF-TOKEN",beforeLogin.csrf()).contentType("application/json").content(payload(Map.of("email",EMAIL,"password",PASSWORD)))).andExpect(status().isOk()).andExpect(jsonPath("$.emailVerified").value(true)).andReturn();
  MockHttpSession authenticated=(MockHttpSession)login.getRequest().getSession(false);
  mvc.perform(authorized(get("/api/auth/me")).session(authenticated)).andExpect(status().isOk()).andExpect(jsonPath("$.emailVerified").value(true));
  mvc.perform(authorized(get("/api/student-profile/"+OTHER)).session(authenticated)).andExpect(status().isForbidden());verifyNoInteractions(profiles);
  Session p=csrf(authenticated);
  for(String path:List.of("/api/jobs/search","/api/internships/search","/api/project-evidence/analyze","/api/ai/copilot/generate","/api/resume-analysis/preview","/api/admin/users"))mvc.perform(authorized(post(path)).session(p.session()).header("X-CSRF-TOKEN",p.csrf()).contentType("application/json").content("{}")).andExpect(status().isForbidden());
  mvc.perform(authorized(post("/api/student-profile")).session(p.session()).header("X-CSRF-TOKEN",p.csrf()).contentType("application/json").content(payload(Map.of("fullName","Beta student","phoneNumber","1234567890")))).andExpect(status().isBadRequest());
  verifyNoInteractions(profiles);
  mvc.perform(authorized(post("/api/student-profile")).session(p.session()).header("X-CSRF-TOKEN",p.csrf()).contentType("application/json").content(payload(Map.of("fullName","Beta student","skills",List.of("Python"),"nextGoal","LEARN_SKILLS","nextGoals",List.of("LEARN_SKILLS","BUILD_PROJECTS"))))).andExpect(status().isOk()).andExpect(jsonPath("$.fullName").value("Beta student")).andExpect(jsonPath("$.phoneNumber").doesNotExist()).andExpect(jsonPath("$.nextGoals[1]").value("BUILD_PROJECTS"));
  verify(profiles).saveProfile(argThat(r->EMAIL.equals(r.getEmail())&&r.getPhoneNumber()==null&&r.getStudentId()==null&&List.of("LEARN_SKILLS","BUILD_PROJECTS").equals(r.getNextGoals())));
  mvc.perform(authorized(get("/api/privacy/export")).session(authenticated)).andExpect(status().isOk()).andExpect(jsonPath("$.profile.fullName").value("Beta student"));
  mvc.perform(authorized(post("/api/privacy/erase")).session(p.session()).header("X-CSRF-TOKEN",p.csrf()).contentType("application/json").content("{}")).andExpect(status().isForbidden());

  Session request=csrf(authenticated);
  mvc.perform(authorized(post("/api/auth/password/reset/request")).session(request.session()).header("X-CSRF-TOKEN",request.csrf()).contentType("application/json").content(payload(Map.of("email",EMAIL)))).andExpect(status().isOk());
  assertNotNull(captured.get("RESET"));
  mvc.perform(authorized(post("/api/auth/password/reset/confirm")).session(request.session()).header("X-CSRF-TOKEN",request.csrf()).contentType("application/json").content(payload(Map.of("token",captured.get("RESET"),"newPassword",NEXT)))).andExpect(status().isOk());
  Session resume=csrf(null);
  mvc.perform(authorized(post("/api/auth/login")).session(resume.session()).header("X-CSRF-TOKEN",resume.csrf()).contentType("application/json").content(payload(Map.of("email",EMAIL,"password",PASSWORD)))).andExpect(status().isUnauthorized());
  var recovered=mvc.perform(authorized(post("/api/auth/login")).session(resume.session()).header("X-CSRF-TOKEN",resume.csrf()).contentType("application/json").content(payload(Map.of("email",EMAIL,"password",NEXT)))).andExpect(status().isOk()).andExpect(jsonPath("$.emailVerified").value(true)).andReturn();
  var signed=(MockHttpSession)recovered.getRequest().getSession(false);Session withdraw=csrf(signed);
  mvc.perform(authorized(post("/api/beta/withdraw")).session(withdraw.session()).header("X-CSRF-TOKEN",withdraw.csrf()).contentType("application/json").content(payload(Map.of("currentPassword",NEXT,"confirmation","WITHDRAW")))).andExpect(status().isOk());
  assertFalse(user.get().getIsActive());assertTrue(user.get().getDeletionPending());
  Session after=csrf(null);
  mvc.perform(authorized(post("/api/auth/login")).session(after.session()).header("X-CSRF-TOKEN",after.csrf()).contentType("application/json").content(payload(Map.of("email",EMAIL,"password",NEXT)))).andExpect(status().isUnauthorized());
  verify(mail,times(2)).send(eq(EMAIL),anyString(),anyString());
  verify(mail,never()).send(eq(OTHER),anyString(),anyString());
 }
}

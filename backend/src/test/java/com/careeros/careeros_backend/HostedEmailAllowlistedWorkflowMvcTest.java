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
 "careeros.beta.enabled=false","careeros.full-invite.enabled=true","careeros.full-invite.email-allowlisted-signup=true","careeros.full-invite.privacy-review-ack=true","careeros.full-invite.full-data-drill-ack=true","careeros.full-invite.deterministic-features-ack=true","careeros.full-invite.hosted-email-drill-ack=true","careeros.full-invite.operator-retention-ack=true","careeros.release.mode=hosted-invite-full","careeros.ops.admission-enabled=true","careeros.ops.preflight-on-start=true",
 "careeros.beta.operator-ack=true","careeros.beta.adults-only-ack=true","careeros.beta.privacy-ops-ack=true","careeros.beta.backup-drill-ack=true",
 "careeros.beta.mail.free-plan-ack=true","careeros.beta.mail.verified-sender-ack=true","careeros.beta.mail.privacy-settings-ack=true","careeros.beta.mail.exclusive-runtime-ack=true","careeros.beta.mail.ledger-handover-ack=true",
 "careeros.beta.contact=operator@fixture-college.edu","careeros.beta.mail.sender=sender@fixture-college.edu","careeros.beta.mail.api-key=fixture-no-network","careeros.mail-validation.enabled=false",
 "spring.data.mongodb.uri=mongodb+srv://fake:synthetic@cluster.example.mongodb.net/careeros_hosted_full_smoke?tls=true&w=majority&timeoutms=5000&serverselectiontimeoutms=5000&connecttimeoutms=5000&sockettimeoutms=5000",
 "spring.mongodb.uri=mongodb+srv://fake:synthetic@cluster.example.mongodb.net/careeros_hosted_full_smoke?tls=true&w=majority&timeoutms=5000&serverselectiontimeoutms=5000&connecttimeoutms=5000&sockettimeoutms=5000"})
@ActiveProfiles({"hosted-pilot","hosted-invite-full"})
@Import({SecurityConfig.class,LocalApiReleaseGate.class,HostedPilotMethodGate.class,HostedBetaBodyGate.class,HostedFullInviteBodyGate.class,AuthService.class,
 AccountActionsService.class,HostedBetaAccountService.class,AttemptLimiter.class,LocalAccountPolicy.class,AuthSessionGuard.class})
class HostedEmailAllowlistedWorkflowMvcTest {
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
 @Test void emailOnlySignupReturnsGenericResponseAndMailboxConsentRequired()throws Exception{
  mvc.perform(authorized(get("/api/beta/status"))).andExpect(status().isServiceUnavailable());
  org.springframework.test.util.ReflectionTestUtils.invokeMethod(fullReady,"markReady");
  AtomicReference<User> user=new AtomicReference<>();Map<String,String> captured=new HashMap<>();Map<String,AccountToken> codes=new HashMap<>();
  when(users.insert(any(User.class))).thenAnswer(i->{User u=i.getArgument(0);u.setId("fictional-account");user.set(u);return u;});
  when(users.findByEmail(anyString())).thenAnswer(i->EMAIL.equals(i.getArgument(0))?Optional.ofNullable(user.get()):Optional.empty());
  when(users.findById(anyString())).thenAnswer(i->"fictional-account".equals(i.getArgument(0))?Optional.ofNullable(user.get()):Optional.empty());
  Set<String> claims=new HashSet<>();when(mongo.insert(any(Document.class),eq("beta_invitation_claims"))).thenAnswer(i->{Document row=i.getArgument(0);if(!claims.add(row.getString("_id")))throw new org.springframework.dao.DuplicateKeyException("fixture");return row;});
  when(mail.availableFor(EMAIL)).thenReturn(true);
  doAnswer(i->{captured.put(i.getArgument(1),i.getArgument(2));return null;}).when(mail).send(eq(EMAIL),anyString(),anyString());
  doAnswer(i->{codes.put(i.getArgument(2),new AccountToken("fixture",i.getArgument(0),i.getArgument(1),i.getArgument(2),i.getArgument(3),i.getArgument(4),i.getArgument(5)));return null;}).when(tokens).issue(anyString(),anyString(),anyString(),anyString(),anyLong(),any());
  when(tokens.consume(anyString(),anyString(),any(),eq(Set.of(EMAIL)))).thenAnswer(i->{AccountToken t=codes.get(i.getArgument(0));if(t==null||!t.digest().equals(i.getArgument(1))||!t.expiresAt().isAfter(i.getArgument(2)))return Optional.empty();codes.remove(i.getArgument(0));return Optional.of(t);});
  when(credentials.confirmEmailAllowlisted(any(User.class),eq(0L),anyString(),eq("Actual name"),eq("full-v1"),any(Instant.class))).thenAnswer(i->{User u=i.getArgument(0);u.setPassword(i.getArgument(2));u.setAuthVersion(1L);u.setIsEmailVerified(true);u.setFullName(i.getArgument(3));u.setBetaConsentAt(i.getArgument(5));u.setBetaAdultAcceptedAt(i.getArgument(5));return true;});
  var statusResult=mvc.perform(authorized(get("/api/beta/status"))).andExpect(status().isOk()).andExpect(jsonPath("$.emailAllowlistedSignup").value(true)).andReturn();
  assertFalse(statusResult.getResponse().getContentAsString().contains(EMAIL));assertFalse(statusResult.getResponse().getContentAsString().contains(INVITE));
  Session first=csrf(null);
  String signup=payload(Map.of("email",EMAIL.toUpperCase(Locale.ROOT),"fullName","Preliminary name","adult",true,"privacyVersion","full-v1"));
  String unknown=payload(Map.of("email",OTHER,"fullName","Preliminary name","adult",true,"privacyVersion","full-v1"));
  mvc.perform(authorized(post("/api/auth/signup")).session(first.session()).header("X-CSRF-TOKEN",first.csrf()).contentType("application/json").content(signup)).andExpect(status().isForbidden());
  mvc.perform(authorized(post("/api/beta/signup")).session(first.session()).contentType("application/json").content(signup)).andExpect(status().isForbidden());
  String generic=mvc.perform(authorized(post("/api/beta/signup")).session(first.session()).header("X-CSRF-TOKEN",first.csrf()).contentType("application/json").content(unknown)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
  assertNull(user.get());verifyNoInteractions(mail);
  mvc.perform(authorized(post("/api/beta/signup")).session(first.session()).header("X-CSRF-TOKEN",first.csrf()).contentType("application/json").content(payload(Map.of("email",EMAIL,"fullName","Preliminary name","adult",true,"privacyVersion","full-v1","inviteToken",INVITE)))).andExpect(status().isBadRequest());
  assertEquals(generic,mvc.perform(authorized(post("/api/beta/signup")).session(first.session()).header("X-CSRF-TOKEN",first.csrf()).contentType("application/json").content(signup)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
  assertEquals(generic,mvc.perform(authorized(post("/api/beta/signup")).session(first.session()).header("X-CSRF-TOKEN",first.csrf()).contentType("application/json").content(signup)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
  assertEquals(1,claims.size());assertNull(user.get().getBetaConsentAt());assertNotNull(user.get().getBetaSignupAttestedAt());verify(mail,times(1)).send(eq(EMAIL),eq("VERIFY"),anyString());
  String code=captured.get("VERIFY");assertNotNull(code);
  mvc.perform(authorized(post("/api/auth/verification/confirm")).session(first.session()).header("X-CSRF-TOKEN",first.csrf()).contentType("application/json").content(payload(Map.of("token",code,"newPassword",PASSWORD)))).andExpect(status().isBadRequest());
  verifyNoInteractions(credentials);
  String verify=payload(Map.of("token",code,"newPassword",PASSWORD,"fullName","Actual name","adult",true,"privacyVersion","full-v1"));
  mvc.perform(authorized(post("/api/auth/verification/confirm")).session(first.session()).contentType("application/json").content(verify)).andExpect(status().isForbidden());
  mvc.perform(authorized(post("/api/auth/verification/confirm")).session(first.session()).header("X-CSRF-TOKEN",first.csrf()).contentType("application/json").content(verify)).andExpect(status().isOk());
  assertEquals("Actual name",user.get().getFullName());assertNotNull(user.get().getBetaConsentAt());
  Session loginCsrf=csrf(null);
  var login=mvc.perform(authorized(post("/api/auth/login")).session(loginCsrf.session()).header("X-CSRF-TOKEN",loginCsrf.csrf()).contentType("application/json").content(payload(Map.of("email",EMAIL,"password",PASSWORD)))).andExpect(status().isOk()).andExpect(jsonPath("$.fullName").value("Actual name")).andExpect(jsonPath("$.emailVerified").value(true)).andReturn();
  MockHttpSession authenticated=(MockHttpSession)login.getRequest().getSession(false);
  mvc.perform(authorized(get("/api/student-profile/"+OTHER)).session(authenticated)).andExpect(status().isForbidden());
  verifyNoInteractions(profiles);verify(mail,never()).send(eq(OTHER),anyString(),anyString());
 }
}

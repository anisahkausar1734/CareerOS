package com.careeros.careeros_backend;

import com.careeros.careeros_backend.config.*;
import com.careeros.careeros_backend.controller.AuthController;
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

@WebMvcTest(controllers={AuthController.class,StudentProfileController.class},
 properties={
 "server.address=127.0.0.1","careeros.allowed-origins=http://localhost:5173",
 "careeros.mail-validation.enabled=true","careeros.release.mode=mail-validation",
 "careeros.mail-validation.controlled-recipient-ack=true","careeros.mail-validation.verified-sender-ack=true",
 "careeros.mail-validation.free-plan-ack=true","careeros.mail-validation.privacy-settings-ack=true",
 "careeros.mail-validation.sender=sender@fixture-college.edu","careeros.mail-validation.recipients=mailbox@fixture-college.edu",
 "careeros.mail-validation.api-key=fictional-test-only-key",
 "spring.mongodb.uri=mongodb+srv://fake:synthetic@cluster.example.mongodb.net/careeros_mail_validation_fixture?tls=true"})
@ActiveProfiles("mail-validation")
@Import({SecurityConfig.class,LocalApiReleaseGate.class,MailValidationMethodGate.class,AuthService.class,
 AccountActionsService.class,AttemptLimiter.class,LocalAccountPolicy.class,AuthSessionGuard.class})
class MailValidationWorkflowMvcTest {
 @Autowired MockMvc mvc; @Autowired ObjectMapper mapper; @Autowired PasswordEncoder encoder;
 @MockitoBean UserRepository users; @MockitoBean AccountTokenStore tokens;
 @MockitoBean AccountCredentialStore credentials; @MockitoBean AccountMailDelivery mail;
 @MockitoBean AuthRateStore rate; @MockitoBean StudentProfileService profiles;
 private static final String EMAIL="mailbox@fixture-college.edu",OTHER="other@fixture-college.edu",PASSWORD="SyntheticPass123!",NEXT="SyntheticPass456!";
 record Session(MockHttpSession session,String csrf){}
 private Session csrf(MockHttpSession session)throws Exception{
  var request=get("/api/auth/csrf");if(session!=null)request.session(session);
  var result=mvc.perform(request).andExpect(status().isOk()).andReturn();
  return new Session((MockHttpSession)result.getRequest().getSession(false),mapper.readTree(result.getResponse().getContentAsString()).get("token").asText());
 }
 private String payload(Map<String,String> m)throws Exception{return mapper.writeValueAsString(m);}
 @Test void approvedInboxVerifiesAndRecoversButCannotCollectStudentData()throws Exception{
  AtomicReference<User> user=new AtomicReference<>();
  Map<String,String> captured=new HashMap<>();Map<String,AccountToken> codes=new HashMap<>();
  when(users.existsByEmail(anyString())).thenAnswer(i->user.get()!=null&&EMAIL.equals(i.getArgument(0)));
  when(users.save(any(User.class))).thenAnswer(i->{User u=i.getArgument(0);u.setId("fictional-account");user.set(u);return u;});
  when(users.findByEmail(anyString())).thenAnswer(i->EMAIL.equals(i.getArgument(0))?Optional.ofNullable(user.get()):Optional.empty());
  when(users.findById(anyString())).thenAnswer(i->"fictional-account".equals(i.getArgument(0))?Optional.ofNullable(user.get()):Optional.empty());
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
  Session first=csrf(null);
  mvc.perform(post("/api/auth/signup").session(first.session()).header("X-CSRF-TOKEN",first.csrf()).contentType("application/json").content(payload(Map.of("email",OTHER,"password",PASSWORD,"fullName","Test")))).andExpect(status().isCreated());
  assertNull(user.get());verifyNoInteractions(users,mail);
  mvc.perform(post("/api/auth/signup").session(first.session()).header("X-CSRF-TOKEN",first.csrf()).contentType("application/json").content(payload(Map.of("email",EMAIL,"password",PASSWORD,"fullName","Do not persist this name")))).andExpect(status().isCreated());
  assertEquals("Mail validation",user.get().getFullName());
  assertFalse(Boolean.TRUE.equals(user.get().getIsEmailVerified()));
  assertNotNull(captured.get("VERIFY"));
  mvc.perform(post("/api/auth/verification/confirm").session(first.session()).header("X-CSRF-TOKEN",first.csrf()).contentType("application/json").content(payload(Map.of("token",captured.get("VERIFY"),"newPassword",PASSWORD)))).andExpect(status().isOk());
  Session beforeLogin=csrf(null);
  MvcResult login=mvc.perform(post("/api/auth/login").session(beforeLogin.session()).header("X-CSRF-TOKEN",beforeLogin.csrf()).contentType("application/json").content(payload(Map.of("email",EMAIL,"password",PASSWORD)))).andExpect(status().isOk()).andExpect(jsonPath("$.mailValidation").value(true)).andReturn();
  MockHttpSession authenticated=(MockHttpSession)login.getRequest().getSession(false);
  mvc.perform(get("/api/auth/me").session(authenticated)).andExpect(status().isOk()).andExpect(jsonPath("$.mailValidation").value(true));
  mvc.perform(get("/api/student-profile/"+EMAIL).session(authenticated)).andExpect(status().isForbidden());verifyNoInteractions(profiles);
  Session request=csrf(authenticated);
  mvc.perform(post("/api/auth/password/reset/request").session(request.session()).header("X-CSRF-TOKEN",request.csrf()).contentType("application/json").content(payload(Map.of("email",EMAIL)))).andExpect(status().isOk());
  assertNotNull(captured.get("RESET"));
  mvc.perform(post("/api/auth/password/reset/confirm").session(request.session()).header("X-CSRF-TOKEN",request.csrf()).contentType("application/json").content(payload(Map.of("token",captured.get("RESET"),"newPassword",NEXT)))).andExpect(status().isOk());
  Session resume=csrf(null);
  mvc.perform(post("/api/auth/login").session(resume.session()).header("X-CSRF-TOKEN",resume.csrf()).contentType("application/json").content(payload(Map.of("email",EMAIL,"password",PASSWORD)))).andExpect(status().isUnauthorized());
  mvc.perform(post("/api/auth/login").session(resume.session()).header("X-CSRF-TOKEN",resume.csrf()).contentType("application/json").content(payload(Map.of("email",EMAIL,"password",NEXT)))).andExpect(status().isOk()).andExpect(jsonPath("$.mailValidation").value(true));
  verify(mail,times(2)).send(eq(EMAIL),anyString(),anyString());
  verify(mail,never()).send(eq(OTHER),anyString(),anyString());
 }
}

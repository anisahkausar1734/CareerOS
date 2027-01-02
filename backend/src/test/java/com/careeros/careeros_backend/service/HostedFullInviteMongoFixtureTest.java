package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.config.HostedFullInvitePolicyTest;
import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import com.careeros.careeros_backend.repository.ResumeRepository;
import com.careeros.careeros_backend.dto.StudentProfileRequest;
import com.careeros.careeros_backend.security.*;
import com.mongodb.client.*;
import com.mongodb.client.model.*;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.bson.types.Binary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.repository.support.MongoRepositoryFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;import java.util.*;
import static com.mongodb.client.model.Filters.*;
import static com.mongodb.client.model.Updates.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Opt-in disposable loopback test only; no operator or hosted runtime API. */
@EnabledIfEnvironmentVariable(named="CAREEROS_FULL_FIXTURE_PHASE",matches="seed|withdraw|finalize")
class HostedFullInviteMongoFixtureTest {
 static final String SRC="careeros_hosted_full_fixture",DST="careeros_hosted_full_restore",A="0123456789abcdef01234567",B="0123456789abcdef01234568",EMAIL="student@fixture-college.edu",OTHER="other@fixture-college.edu",PASSWORD="fictional-only-password-01";
 static final ObjectId AID=new ObjectId(A),BID=new ObjectId(B);static final String PERIOD="fixture-mail-period";
 static final List<String> OWNED=List.of("account_tokens","beta_owned_creation_limits","applications","interview_practice_sessions","career_ai_copilot_results","career_notification_state","career_guided_plans","career_progress_snapshots","career_explorer_saved","professional_records","help_feedback_logs","resume_builder_drafts","resume_portfolio","resumes","projects","skill_gap_analysis","local_roadmap_completions","student_profiles");
 static final List<String> PROVIDER_LEDGERS=List.of("jsearch_request_budget","github_evidence_request_budget","career_ai_quota");
 static Map<String,Set<Document>> ledgerSnapshot(MongoDatabase db){var out=new LinkedHashMap<String,Set<Document>>();for(String name:PROVIDER_LEDGERS)out.put(name,new HashSet<>(db.getCollection(name).find().into(new ArrayList<>())));return out;}
 static final byte[] PDF_MARKER="%PDF-1.4 synthetic private byte fixture".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
 static Bson pending(){return and(eq("_id",AID),eq("email",EMAIL),eq("role","STUDENT"),eq("ownershipSchema",1),eq("betaPrivacyVersion","full-v1"),eq("isActive",false),eq("deletionPending",true),eq("authVersion",3L));}
 static Map<?,?> inspect(MongoDatabase db,String expected,long version,boolean quiesced){return HostedFullInventoryDriver.inspect(db,expected,A,version,quiesced);}
 static void refused(String code,Runnable action){var e=assertThrows(IllegalStateException.class,action::run);assertEquals("FULL_CLEANUP_REFUSED:"+code,e.getMessage());System.out.println("PASS full refusal: "+code);}
 static void exactDelete(MongoDatabase db){
  assertTrue(Set.of(SRC,DST).contains(db.getName()));var plan=inspect(db,db.getName(),3,true);assertEquals(true,plan.get("manualDeletionEligible"));var retained=ledgerSnapshot(db);var counts=(Map<?,?>)plan.get("deleteCounts");
  assertEquals(1,db.getCollection("users").countDocuments(pending()));
  for(String name:OWNED){String key=name.equals("account_tokens")?"accountId":"ownerAccountId";var collection=db.getCollection(name);Bson target=and(eq("email",EMAIL),eq(key,A));
   assertEquals(0,collection.countDocuments(and(or(eq("email",EMAIL),eq(key,A)),nor(target))));long expected=((Number)counts.get(name)).longValue();assertEquals(expected,collection.countDocuments(target));var removed=collection.deleteMany(target);assertTrue(removed.wasAcknowledged());assertEquals(expected,removed.getDeletedCount());assertEquals(0,collection.countDocuments(target));
   if(!name.equals("account_tokens"))assertTrue(collection.countDocuments(and(eq("email",OTHER),eq(key,B)))>0);
  }
  var deleted=db.getCollection("users").deleteOne(pending());assertTrue(deleted.wasAcknowledged());assertEquals(1,deleted.getDeletedCount());assertEquals(1,db.getCollection("users").countDocuments(and(eq("_id",BID),eq("isActive",true))));assertEquals(1,db.getCollection("users").countDocuments());assertEquals(2,db.getCollection("beta_invitation_claims").countDocuments());assertEquals(6L,((Number)db.getCollection("auth_rate_windows").find(eq("_id",PERIOD)).first().get("count")).longValue());
  for(String name:List.of("resumes","resume_portfolio")){var other=db.getCollection(name).find(eq("ownerAccountId",B)).first();assertNotNull(other);assertArrayEquals(PDF_MARKER,other.get("pdfBytes",Binary.class).getData());}
  assertEquals(retained,ledgerSnapshot(db));System.out.println("PASS exact full-scope synthetic owner deletion: all 18 child collections including private bytes and AI result, other account and provider quotas retained");
 }
 static void verifyPortfolioRevisionRoundTrip(MongoTemplate mongo,UserRepository users,User owner)throws Exception{
  var factory=new MongoRepositoryFactory(mongo);
  var service=new ResumePortfolioService(mongo,factory.getRepository(StudentProfileRepository.class),users,factory.getRepository(ResumeRepository.class));
  byte[] pdfBytes;
  try(var doc=new org.apache.pdfbox.pdmodel.PDDocument();var out=new java.io.ByteArrayOutputStream()){
   var page=new org.apache.pdfbox.pdmodel.PDPage();doc.addPage(page);
   try(var content=new org.apache.pdfbox.pdmodel.PDPageContentStream(doc,page)){
    content.beginText();
    content.setFont(new org.apache.pdfbox.pdmodel.font.PDType1Font(org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA),12);
    content.newLineAtOffset(50,720);content.showText("Fictional resume evidence");content.endText();
   }
   doc.save(out);pdfBytes=out.toByteArray();
  }
  String recordId=UUID.randomUUID().toString();
  OwnerTestContext.bind(owner);
  try{
   var first=service.create(EMAIL,new org.springframework.mock.web.MockMultipartFile("file","fixture-archive.pdf","application/pdf",pdfBytes.clone()),"Fictional archive",recordId);
   var review=service.review(EMAIL,recordId,"");
   assertEquals("READY",review.status());assertEquals(0,first.uploadedAt().getNano()%1_000_000);
   assertEquals(first.uploadedAt(),review.uploadedAt());assertEquals(first.fileName(),review.fileName());
   assertEquals(first,service.list(EMAIL).get(0));
   assertEquals(first,service.create(EMAIL,new org.springframework.mock.web.MockMultipartFile("file","fixture-archive.pdf","application/pdf",pdfBytes.clone()),"Fictional archive",recordId));
   // Same canonical portfolio: refined text/layout uses a shared slot, but stores no duplicate PDF.
   String refinedId=UUID.randomUUID().toString(),text="Fictional learner\nProjects\nBuilt Python task tool";
   var approved=new RefinedResumeData.SaveRequest(refinedId,null,"Fictional refined",text,"REFERENCE","SERIF",12,"ACCENT",true);
   var created=service.createRefined(EMAIL,approved);assertTrue(created.refined());assertEquals(1L,created.refinementRevision());assertNull(created.fileName());
   assertEquals(created,service.createRefined(EMAIL,approved));
   assertEquals(created,service.createRefined(EMAIL,new RefinedResumeData.SaveRequest(UUID.randomUUID().toString(),null,"Other name",text,"REFERENCE","SERIF",12,"ACCENT",true)));
   var restored=service.getRefined(EMAIL,refinedId);assertEquals(created,restored.metadata());assertEquals(text,restored.content().text());assertEquals("REFERENCE",restored.content().template());
   var stored=mongo.getCollection("resume_portfolio").find(eq("recordId",refinedId)).first();assertNotNull(stored);assertEquals(A,stored.getString("ownerAccountId"));assertNull(stored.get("pdfBytes"));assertEquals(text,stored.getString("resumeText"));
   var altered=new RefinedResumeData.SaveRequest(null,1L,"Fictional updated",text+"\nTested task handling","MODERN","SANS",11,"LINE",true);
   var updated=service.updateRefined(EMAIL,refinedId,altered);assertEquals(2L,updated.refinementRevision());assertEquals(refinedId,updated.recordId());
   assertEquals(updated,service.updateRefined(EMAIL,refinedId,altered));
   assertEquals(409,assertThrows(ResponseStatusException.class,()->service.updateRefined(EMAIL,refinedId,new RefinedResumeData.SaveRequest(null,1L,"Stale","Fictional stale text","MINIMAL","SANS",11,"LINE",true))).getStatusCode().value());
   assertEquals(409,assertThrows(ResponseStatusException.class,()->service.deleteRefined(EMAIL,refinedId,1L)).getStatusCode().value());
   String exported=new tools.jackson.databind.ObjectMapper().writeValueAsString(new LocalPrivacyService(mongo,users,new BCryptPasswordEncoder(4),false).exportFull(EMAIL));
   assertTrue(exported.contains("Fictional updated"));assertTrue(exported.contains("Tested task handling"));assertTrue(exported.contains("refinementTemplate"));assertFalse(exported.contains("pdfBytes"));
   assertEquals(2,service.list(EMAIL).size());assertArrayEquals(pdfBytes,service.download(EMAIL,recordId));
   service.delete(EMAIL,refinedId);assertEquals(2,service.list(EMAIL).size());
   service.deleteRefined(EMAIL,refinedId,2L);assertEquals(1,service.list(EMAIL).size());
   System.out.println("PASS real Mongo canonical refined version exact reopen/layout, dedup/shared slots, update CAS, export and delete without changing original PDF");
   service.delete(EMAIL,recordId);assertTrue(service.list(EMAIL).isEmpty());
  }finally{OwnerTestContext.clear();}
  System.out.println("PASS real Mongo portfolio creation, immediate review/list and retry share exact BSON revision");
 }
 @Test void actualFixture()throws Exception{
  String port=System.getenv("CAREEROS_FULL_FIXTURE_PORT");assertNotNull(port);assertTrue(port.matches("[0-9]{5}"));assertTrue(Integer.parseInt(port)>20000&&Integer.parseInt(port)<65536);
  String mode=System.getenv("CAREEROS_FULL_FIXTURE_MODE");assertTrue(Set.of("LOCAL_DISPOSABLE_TEST_ONLY","PUBLIC_CI_DISPOSABLE_TEST_ONLY").contains(mode));
  if(mode.equals("PUBLIC_CI_DISPOSABLE_TEST_ONLY")){assertEquals("true",System.getenv("GITHUB_ACTIONS"));assertTrue(Set.of("refs/heads/validation-full-data","refs/heads/validation-full-provider-data","refs/heads/validation-email-allowlist").contains(System.getenv("GITHUB_REF")));assertEquals("anisahkausar1734/CareerOS",System.getenv("GITHUB_REPOSITORY"));}
  try(var client=MongoClients.create("mongodb://127.0.0.1:"+port+"/?directConnection=true&serverSelectionTimeoutMS=3000")){
   assertTrue(client.listDatabaseNames().into(new ArrayList<>()).stream().allMatch(x->Set.of("admin","local","config",SRC,DST).contains(x)));
   var source=client.getDatabase(SRC);var restore=client.getDatabase(DST);var mongo=new MongoTemplate(client,SRC);var users=new MongoRepositoryFactory(mongo).getRepository(UserRepository.class);var passwords=new BCryptPasswordEncoder(10);
   switch(System.getenv("CAREEROS_FULL_FIXTURE_PHASE")){
    case "seed" -> {
     assertTrue(mongo.getCollectionNames().isEmpty());Instant now=Instant.now();
     for(var p:Map.of(A,EMAIL,B,OTHER).entrySet()){
      String id=p.getKey(),email=p.getValue();users.insert(User.builder().id(id).email(email).role("STUDENT").fullName(id.equals(A)?"Synthetic A":"Synthetic B").password(passwords.encode(PASSWORD)).isActive(true).isEmailVerified(true).authVersion(2L).ownershipSchema(1).deletionPending(false).betaPrivacyVersion("full-v1").betaConsentAt(now).betaAdultAcceptedAt(now).build());
      // The genuine insertion happens before the legacy synthetic metadata fixture.
      // Cleanup leaves exactly the original expected per-owner collection counts.
      if(id.equals(A))verifyPortfolioRevisionRoundTrip(mongo,users,users.findById(A).orElseThrow());
      for(String name:List.of("student_profiles","resumes","resume_portfolio","projects","applications","career_ai_copilot_results")){
       Document row=new Document("_id",id+name).append("email",email).append("ownerAccountId",id);
       if(name.equals("student_profiles"))row.append("fullName",id.equals(A)?"Synthetic A":"Synthetic B").append("skills",List.of("Java")).append("nextGoal",id.equals(A)?"EXPLORE_CAREERS":"LEARN_SKILLS");
       if(name.equals("projects"))row.append("projectName",id.equals(A)?"Own project":"Other private project").append("description","synthetic");
       if(name.equals("career_ai_copilot_results"))row.append("resultId",java.util.UUID.randomUUID().toString()).append("feature","COPILOT").append("model","openai/gpt-oss-20b").append("promptVersion",AiCopilotProtocol.VERSION).append("language","ENGLISH").append("status","SUCCEEDED").append("hidden",false).append("answer",new Document("answer",id.equals(A)?"Own career guidance":"Other private career guidance").append("nextSteps",List.of("Practice SQL.")).append("uncertainties",List.of()));
       if(name.equals("applications"))row.append("company",id.equals(A)?"Own applicant fixture":"Other private applicant fixture").append("role","Engineer");
       if(Set.of("resumes","resume_portfolio").contains(name))row.append(name.equals("resumes")?"resumeFileName":"fileName","fixture.pdf").append("resumeText",id.equals(A)?"Own resume evidence":"Other resume evidence").append("pdfBytes",new Binary(PDF_MARKER)).append("pageCount",1).append("pagesWithUsableText",1);
       source.getCollection(name).insertOne(row);
      }
     }
     // Actual Mongo repository/service round trip: both profiles initially use legacy scalar records.
     var profileRepo=new MongoRepositoryFactory(mongo).getRepository(StudentProfileRepository.class);
     var resumeRepo=new MongoRepositoryFactory(mongo).getRepository(ResumeRepository.class);
     var profileService=new StudentProfileService(profileRepo,resumeRepo,mongo);
     var existing=users.findById(A).orElseThrow();OwnerTestContext.bind(existing);
     try{
      assertEquals(List.of("EXPLORE_CAREERS"),profileService.getProfile(EMAIL).getNextGoals());
      var choices=List.of("BUILD_PROJECTS","FIND_INTERNSHIP");
      var saved=profileService.saveProfile(StudentProfileRequest.builder().email(EMAIL).fullName("Synthetic A").nextGoals(choices).nextGoal(choices.get(0)).build());
      assertEquals(choices,saved.getNextGoals());assertEquals(choices.get(0),saved.getNextGoal());
      assertEquals(choices,new StudentProfileService(profileRepo,resumeRepo,mongo).getProfile(EMAIL).getNextGoals());
      var stored=source.getCollection("student_profiles").find(eq("email",EMAIL)).first();assertNotNull(stored);assertEquals(A,stored.getString("ownerAccountId"));assertEquals(choices,stored.getList("nextGoals",String.class));
      // Older client sends the same main goal; the second one must survive.
      assertEquals(choices,profileService.updateProfile(EMAIL,StudentProfileRequest.builder().email(EMAIL).fullName("Synthetic A").nextGoal(choices.get(0)).build()).getNextGoals());
      var reordered=List.of("FIND_INTERNSHIP","BUILD_PROJECTS");
      assertEquals(reordered,profileService.updateProfile(EMAIL,StudentProfileRequest.builder().email(EMAIL).fullName("Synthetic A").nextGoals(reordered).nextGoal(reordered.get(0)).build()).getNextGoals());
      var cleared=profileService.updateProfile(EMAIL,StudentProfileRequest.builder().email(EMAIL).fullName("Synthetic A").nextGoals(List.of()).build());assertTrue(cleared.getNextGoals().isEmpty());assertNull(cleared.getNextGoal());
      profileService.updateProfile(EMAIL,StudentProfileRequest.builder().email(EMAIL).fullName("Synthetic A").nextGoals(reordered).build());
      assertThrows(ResponseStatusException.class,()->profileService.getProfile(OTHER));
      assertThrows(ResponseStatusException.class,()->profileService.saveProfile(StudentProfileRequest.builder().email(OTHER).fullName("Foreign attempt").nextGoals(choices).build()));
     }finally{OwnerTestContext.clear();}
     var otherUser=users.findById(B).orElseThrow();OwnerTestContext.bind(otherUser);
     try{assertEquals(List.of("LEARN_SKILLS"),profileService.getProfile(OTHER).getNextGoals());assertEquals("LEARN_SKILLS",profileService.getProfile(OTHER).getNextGoal());assertFalse(source.getCollection("student_profiles").find(eq("email",OTHER)).first().containsKey("nextGoals"));assertThrows(ResponseStatusException.class,()->profileService.getProfile(EMAIL));}finally{OwnerTestContext.clear();}
     System.out.println("PASS actual Mongo multiple ordered goals, primary, legacy scalar compatibility, clearing, private owner read/write isolation");
     OwnerTestContext.bind(existing);try{var own=new LocalPrivacyService(mongo,users,passwords,false).exportFull(EMAIL);String json=new tools.jackson.databind.ObjectMapper().writeValueAsString(own);assertTrue(json.contains("Own resume evidence"));assertTrue(json.contains("Own project"));assertTrue(json.contains("Own career guidance"));assertTrue(json.contains("full-v1"));assertTrue(json.contains("nextGoals"));assertTrue(json.contains("FIND_INTERNSHIP"));assertTrue(json.contains("BUILD_PROJECTS"));assertFalse(json.contains("LEARN_SKILLS"));assertFalse(json.contains("Other private"));assertFalse(json.contains("Other resume"));assertFalse(json.contains("pdfBytes"));assertFalse(json.contains("password"));assertThrows(ResponseStatusException.class,()->new LocalPrivacyService(mongo,users,passwords,false).exportFull(OTHER));}finally{OwnerTestContext.clear();}
     for(var p:Map.of(A,EMAIL,B,OTHER).entrySet()){
      String id=p.getKey(),email=p.getValue();for(String name:OWNED){if(Set.of("student_profiles","resumes","resume_portfolio","projects","applications","career_ai_copilot_results").contains(name))continue;
       if(name.equals("beta_owned_creation_limits")){for(String res:List.of("projects","applications"))source.getCollection(name).insertOne(new Document("_id","beta-create:"+res+":"+id).append("email",email).append("ownerAccountId",id).append("resource",res).append("count",1L));continue;}
       Document row=new Document("_id",id+name).append("email",email).append(name.equals("account_tokens")?"accountId":"ownerAccountId",id);if(name.equals("account_tokens"))row.append("digest",AuthDigests.sha256(id+"token")).append("expiresAt",Date.from(now.plusSeconds(3600)));source.getCollection(name).insertOne(row);
      }
      source.getCollection("beta_invitation_claims").insertOne(new Document("_id",AuthDigests.sha256("beta-invite|"+email)).append("recipientHash",AuthDigests.sha256(email)));
     }
     Instant floor=Instant.parse("2026-12-27T12:00:00Z");source.getCollection("jsearch_request_budget").insertMany(List.of(new Document("_id","billing-cycle").append("start",Date.from(Instant.parse("2026-12-22T00:00:00Z"))).append("end",Date.from(Instant.parse("2027-01-22T00:00:00Z"))).append("count",4L).append("blocked",false),new Document("_id","2026-12-27").append("count",0L)));
     source.getCollection("github_evidence_request_budget").insertOne(new Document("_id","2026-12-27T12:00:00Z").append("count",2L).append("blocked",false));
     source.getCollection("career_ai_quota").insertOne(new Document("_id","groq-copilot-v1").append("day","2026-12-27").append("month","2026-12").append("revision",6L).append("dailyRequests",2L).append("monthlyRequests",3L).append("dailyTokens",14336L).append("monthlyTokens",21504L).append("spacingSeconds",90).append("nextAllowedAt",Date.from(floor)));
     source.getCollection("auth_rate_windows").insertOne(new Document("_id",PERIOD).append("count",5L).append("expiresAt",Date.from(now.plusSeconds(3600))));
     for(String name:List.of("users","student_profiles","resumes","skill_gap_analysis"))source.getCollection(name).createIndex(Indexes.ascending("email"),new IndexOptions().unique(true));source.getCollection("account_tokens").createIndex(Indexes.ascending("digest"),new IndexOptions().unique(true));for(String name:List.of("account_tokens","auth_rate_windows"))source.getCollection(name).createIndex(Indexes.ascending("expiresAt"),new IndexOptions().expireAfter(0L,java.util.concurrent.TimeUnit.SECONDS));
     System.out.println("PASS real Mongo full export, own private PDF metadata, foreign owner denial and full 18-collection/provider-ledger fixture seeded");
    }
    case "withdraw" -> {
     var u=users.findById(A).orElseThrow();var policy=HostedFullInvitePolicyTest.valid(u.getBetaConsentAt().plusSeconds(1));var beta=com.careeros.careeros_backend.config.HostedBetaPolicy.from(policy);var local=new LocalAccountPolicy("0.0.0.0",false,"");ReflectionTestUtils.setField(local,"beta",beta);var actions=mock(AccountActionsService.class);var service=new HostedBetaAccountService(beta,mongo,users,passwords,actions,local);
     OwnerTestContext.bind(u);try{service.withdraw(EMAIL,new HostedBetaAccountService.Withdrawal(PASSWORD,"WITHDRAW"));assertThrows(ResponseStatusException.class,()->new LocalPrivacyService(mongo,users,passwords,false).exportFull(EMAIL));}finally{OwnerTestContext.clear();}assertEquals(1,source.getCollection("users").countDocuments(pending()));verifyNoInteractions(actions);System.out.println("PASS actual full invite withdrawal CAS and stale private export denial");
    }
    case "finalize" -> {
     assertEquals(2,restore.getCollection("users").countDocuments(eq("isActive",true)));assertEquals(List.of("FIND_INTERNSHIP","BUILD_PROJECTS"),restore.getCollection("student_profiles").find(eq("email",EMAIL)).first().getList("nextGoals",String.class));assertEquals("LEARN_SKILLS",restore.getCollection("student_profiles").find(eq("email",OTHER)).first().getString("nextGoal"));for(String name:OWNED)assertEquals(name.equals("beta_owned_creation_limits")?4L:2L,restore.getCollection(name).countDocuments());
     for(String name:List.of("users","student_profiles","resumes","skill_gap_analysis"))assertTrue(restore.getCollection(name).listIndexes().into(new ArrayList<>()).stream().anyMatch(d->Boolean.TRUE.equals(d.get("unique"))&&d.get("key",Document.class).containsKey("email")));
     for(String name:List.of("account_tokens","auth_rate_windows"))assertTrue(restore.getCollection(name).listIndexes().into(new ArrayList<>()).stream().anyMatch(d->d.get("expireAfterSeconds") instanceof Number n&&n.longValue()==0));
     refused("TARGET_CONFIG",()->inspect(restore,SRC,3,true));refused("PENDING_ACCOUNT_MISMATCH",()->inspect(source,SRC,2,true));source.createCollection("unreviewed_fixture");refused("UNKNOWN_COLLECTION",()->inspect(source,SRC,3,true));source.getCollection("unreviewed_fixture").drop();
     source.getCollection("resume_refinements").insertOne(new Document("_id","synthetic-legacy"));refused("UNEXPECTED_STUDENT_DATA",()->inspect(source,SRC,3,true));assertEquals(1,source.getCollection("resume_refinements").deleteOne(eq("_id","synthetic-legacy")).getDeletedCount());
     source.getCollection("projects").insertOne(new Document("_id","unbound").append("email",OTHER).append("ownerAccountId",A));refused("UNBOUND_OR_MISMATCHED_ROW",()->inspect(source,SRC,3,true));assertEquals(1,source.getCollection("projects").deleteOne(eq("_id","unbound")).getDeletedCount());assertEquals(false,inspect(source,SRC,3,false).get("manualDeletionEligible"));
     assertEquals(1,source.getCollection("auth_rate_windows").updateOne(eq("_id",PERIOD),inc("count",1L)).getModifiedCount());
     Instant uncertain=Instant.parse("2026-12-27T12:01:00Z");String pending=java.util.UUID.randomUUID().toString();
     assertEquals(1,source.getCollection("jsearch_request_budget").updateOne(eq("_id","billing-cycle"),combine(inc("count",1L),set("blocked",true),set("pendingId",pending),set("pendingAt",Date.from(uncertain)))).getModifiedCount());assertEquals(1,source.getCollection("jsearch_request_budget").updateOne(eq("_id","2026-12-27"),inc("count",1L)).getModifiedCount());
     assertEquals(1,source.getCollection("github_evidence_request_budget").updateOne(eq("_id","2026-12-27T12:00:00Z"),combine(inc("count",1L),set("blocked",true))).getModifiedCount());
     assertEquals(1,source.getCollection("career_ai_quota").updateOne(eq("_id","groq-copilot-v1"),combine(inc("revision",2L),inc("dailyRequests",1L),inc("monthlyRequests",1L),inc("dailyTokens",7168L),inc("monthlyTokens",7168L),set("blockedAt",Date.from(uncertain)),set("nextAllowedAt",Date.from(uncertain.plusSeconds(90))))).getModifiedCount());
     var providerCurrent=ledgerSnapshot(source);var claims=source.getCollection("beta_invitation_claims").find().into(new ArrayList<>());exactDelete(source);
     assertEquals(1,restore.getCollection("users").updateOne(and(eq("_id",AID),eq("authVersion",2L),eq("isActive",true)),combine(set("isActive",false),set("deletionPending",true),inc("authVersion",1L))).getModifiedCount());var revoked=restore.getCollection("account_tokens").deleteMany(new Document());assertTrue(revoked.wasAcknowledged());assertEquals(2,revoked.getDeletedCount());assertEquals(1,restore.getCollection("auth_rate_windows").updateOne(and(eq("_id",PERIOD),eq("count",5L)),set("count",6L)).getModifiedCount());assertEquals(new HashSet<>(claims),new HashSet<>(restore.getCollection("beta_invitation_claims").find().into(new ArrayList<>())));
     // Synthetic only: reconcile every authoritative charged provider row, never reset or reopen pending/block.
     for(var ledger:providerCurrent.entrySet())for(Document row:ledger.getValue()){var old=restore.getCollection(ledger.getKey()).find(eq("_id",row.get("_id"))).first();assertNotNull(old);for(String key:List.of("count","revision","dailyRequests","monthlyRequests","dailyTokens","monthlyTokens"))if(row.get(key) instanceof Number n)assertTrue(old.get(key) instanceof Number previous&&n.longValue()>=previous.longValue());var replacement=restore.getCollection(ledger.getKey()).replaceOne(eq("_id",row.get("_id")),row);assertTrue(replacement.wasAcknowledged());assertEquals(1,replacement.getMatchedCount());}
     assertEquals(providerCurrent,ledgerSnapshot(restore));exactDelete(restore);
     System.out.println("PASS full encrypted restore fixture reconciliation, no account reactivation or automatic deletion");
    }
    default -> fail("Unexpected fixture phase");
   }
  }
 }
}

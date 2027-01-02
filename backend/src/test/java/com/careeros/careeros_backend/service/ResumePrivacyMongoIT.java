package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.config.SyntheticErasurePolicy;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.*;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import com.mongodb.ConnectionString;
import com.mongodb.client.MongoClients;
import org.apache.pdfbox.pdmodel.*;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.repository.support.MongoRepositoryFactory;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.io.ByteArrayOutputStream;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/** Opt-in only. Fresh dedicated disposable local Mongo; no remote URI, no real student records.
 * The enclosing test harness owns and removes the temporary daemon/storage directory. */
class ResumePrivacyMongoIT {
    static final String A="privacy-a@example.test", B="privacy-b@example.test";
    @Test void actualOwnerScopedReplacementOrphanRemovalExportAndSyntheticErase() throws Exception {
        String uri=System.getenv("CAREEROS_PRIVACY_IT_MONGO_URI");
        SyntheticErasurePolicy.requireDisposableUri(uri);
        try(var client=MongoClients.create(uri)){
            MongoTemplate db=new MongoTemplate(client,new ConnectionString(uri).getDatabase());
            assertTrue(db.getCollectionNames().isEmpty(),"Use a fresh disposable namespace only");
            for(String collection:List.of("users","student_profiles","resumes","skill_gap_analysis"))
                db.getCollection(collection).createIndex(new Document("email",1),new com.mongodb.client.model.IndexOptions().unique(true));
            var repositories=new MongoRepositoryFactory(db);
            var resumes=repositories.getRepository(ResumeRepository.class);
            var profiles=repositories.getRepository(StudentProfileRepository.class);
            var users=repositories.getRepository(UserRepository.class);
            var passwords=new BCryptPasswordEncoder(4);
            var lifecycle=new ResumePrivacyLifecycle(db);
            var service=new ResumeService(resumes,lifecycle,db);
            var privacy=new LocalPrivacyService(db,users,passwords,true);
            for(String account:List.of(A,B)){
                users.insert(User.builder().email(account).fullName("Fictional").role("STUDENT").isActive(true).isEmailVerified(true).authVersion(0L).password(passwords.encode("synthetic-only-password")).build());
                profiles.insert(StudentProfile.builder().email(account).fullName("Fictional").studentId("SAMPLE").phoneNumber("000000").hasResume(true).resumeAnalysisCompleted(true).build());
                OwnerTestContext.bind(users.findByEmail(account).orElseThrow());
                service.uploadResume(account,pdf());
                for(String collection:ResumePrivacyLifecycle.RETIRED)db.getCollection(collection).insertOne(row(account));
                for(String collection:List.of("projects","applications","local_roadmap_completions","interview_sessions"))db.getCollection(collection).insertOne(row(account));
                db.getCollection("skill_gap_analysis").insertOne(row(account).append("resumeConsidered",account.equals(B)).append("rubricVersion",RoleSkillRubric.VERSION));
            }
            OwnerTestContext.bind(users.findByEmail(A).orElseThrow());
            var profileService=new StudentProfileService(profiles,resumes,db);
            var corrected=profileService.updateProfile(A,com.careeros.careeros_backend.dto.StudentProfileRequest.builder().email(A).fullName("Corrected Fictional Name").phoneNumber(" ").studentId(" ").exploring(true).build());
            assertNull(corrected.getPhoneNumber());assertNull(corrected.getStudentId());assertTrue(corrected.getHasResume());
            assertNull(profiles.findByEmail(A).orElseThrow().getPhoneNumber());assertEquals("SAMPLE",profiles.findByEmail(B).orElseThrow().getStudentId());
            byte[] old=resumes.findByEmail(A).orElseThrow().getPdfBytes();
            assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.uploadResume(A,new MockMultipartFile("file","bad.pdf","application/pdf",new byte[]{1,2,3})));
            assertArrayEquals(old,resumes.findByEmail(A).orElseThrow().getPdfBytes());
            for(String collection:ResumePrivacyLifecycle.RETIRED)assertEquals(1,count(db,collection,A));
            service.uploadResume(A,pdf());
            for(String collection:ResumePrivacyLifecycle.RETIRED){assertEquals(0,count(db,collection,A));assertEquals(1,count(db,collection,B));}
            assertEquals(1,count(db,"skill_gap_analysis",A)); // actual reviewed current declared skills only
            assertEquals(1,count(db,"skill_gap_analysis",B));
            assertTrue(resumes.existsByEmailAndPdfBytesIsNotNull(A));
            assertTrue(profiles.findByEmail(A).orElseThrow().getHasResume());
            assertFalse(profiles.findByEmail(A).orElseThrow().getResumeAnalysisCompleted());
            assertTrue(resumes.existsByEmailAndPdfBytesIsNotNull(B));
            for(String collection:List.of("projects","applications","local_roadmap_completions","interview_sessions"))assertEquals(1,count(db,collection,A));
            // Simulate an orphaned historical artifact after the former PDF row is gone.
            resumes.deleteAllByEmail(A);
            db.getCollection("ats_analysis").insertOne(row(A));
            db.getCollection("skill_gap_analysis").deleteMany(new Document("email",A));
            db.getCollection("skill_gap_analysis").insertOne(row(A).append("resumeConsidered",true));
            service.deleteResume(A);service.deleteResume(A);
            assertFalse(resumes.existsByEmailAndPdfBytesIsNotNull(A));
            assertEquals(0,count(db,"ats_analysis",A));assertEquals(0,count(db,"skill_gap_analysis",A));
            assertEquals(1,count(db,"ats_analysis",B));assertEquals(1,count(db,"skill_gap_analysis",B));
            assertFalse(profiles.findByEmail(A).orElseThrow().getHasResume());
            var export=privacy.export(A).toString();assertFalse(export.contains(B));assertFalse(export.contains("synthetic-only-password"));assertFalse(export.contains("pdfBytes"));
            String oldOwner=users.findByEmail(A).orElseThrow().getId();
            assertTrue(privacy.erase(A,"synthetic-only-password","DELETE MY ACCOUNT"));
            assertTrue(users.findByEmail(A).isEmpty());assertTrue(users.findByEmail(B).isPresent());
            for(String collection:LocalPrivacyService.OWNED)assertEquals(0,count(db,collection,A));
            assertTrue(resumes.existsByEmailAndPdfBytesIsNotNull(B));
            // New same-email account has a different immutable ID and cannot adopt
            // intentionally seeded fictional orphan rows. No real migration or deletion.
            User fresh=users.insert(User.builder().email(A).fullName("New fictional").role("STUDENT").isActive(true).isEmailVerified(true).authVersion(0L).ownershipSchema(1).build());
            assertNotEquals(oldOwner,fresh.getId());OwnerTestContext.bind(fresh);
            profiles.insert(StudentProfile.builder().email(A).ownerAccountId(oldOwner).fullName("Old private profile").build());
            resumes.insert(Resume.builder().email(A).ownerAccountId(oldOwner).resumeText("Old private PDF").pdfBytes(pdf().getBytes()).build());
            db.getCollection("ats_analysis").insertOne(row(A).append("ownerAccountId",oldOwner));
            db.getCollection("resume_analysis").insertOne(row(A).append("privateLegacy","old unbound row"));
            assertThrows(org.springframework.web.server.ResponseStatusException.class,()->profileService.getProfile(A));
            assertThrows(com.careeros.careeros_backend.exception.ResumeNotFoundException.class,()->service.download(A));
            assertThrows(org.springframework.web.server.ResponseStatusException.class,()->profileService.saveProfile(com.careeros.careeros_backend.dto.StudentProfileRequest.builder().email(A).fullName("New fictional").exploring(true).build()));
            service.deleteResume(A);
            assertEquals(oldOwner,profiles.findByEmail(A).orElseThrow().getOwnerAccountId());
            assertEquals(oldOwner,resumes.findByEmail(A).orElseThrow().getOwnerAccountId());
            assertEquals(1,count(db,"ats_analysis",A));assertEquals(1,count(db,"resume_analysis",A));
            assertFalse(privacy.export(A).toString().contains("Old private"));
            // Operator-created fictional orphan rows only: remove these blockers from the
            // disposable test namespace so the new account can create its own records.
            db.getCollection("student_profiles").deleteOne(new Document("email",A).append("ownerAccountId",oldOwner));
            db.getCollection("resumes").deleteOne(new Document("email",A).append("ownerAccountId",oldOwner));
            profileService.saveProfile(com.careeros.careeros_backend.dto.StudentProfileRequest.builder().email(A).fullName("New fictional").exploring(true).build());
            service.uploadResume(A,pdf());
            assertEquals(fresh.getId(),profiles.findByEmail(A).orElseThrow().getOwnerAccountId());
            assertEquals(fresh.getId(),resumes.findByEmail(A).orElseThrow().getOwnerAccountId());
            assertEquals(1,count(db,"ats_analysis",A));assertEquals(1,count(db,"resume_analysis",A));
            assertTrue(privacy.export(A).toString().contains("New fictional"));
            // Exercise actual Mongo mapping/query behavior on the other active reviewed stores, too.
            var projects=repositories.getRepository(ProjectRepository.class);var apps=repositories.getRepository(ApplicationRepository.class);
            var portfolio=new LocalPortfolioService(projects,db);var tracker=new ApplicationService(apps,db);
            Project orphanProject=projects.insert(Project.builder().email(A).ownerAccountId(oldOwner).projectName("Old private project").portfolioStatus("PLANNED").build());
            Application orphanApp=apps.insert(Application.builder().email(A).ownerAccountId(oldOwner).company("Old private company").role("Intern").listingId("fixture-listing").status("SAVED").build());
            assertTrue(portfolio.list(A).isEmpty());assertTrue(tracker.getApplications(A).isEmpty());
            assertThrows(org.springframework.web.server.ResponseStatusException.class,()->portfolio.delete(A,orphanProject.getId()));
            var appRequest=new com.careeros.careeros_backend.dto.ApplicationRequest();appRequest.setEmail(A);appRequest.setCompany("Fictional new company");appRequest.setRole("Intern");appRequest.setListingId("fixture-listing");appRequest.setStatus("SAVED");
            assertThrows(org.springframework.web.server.ResponseStatusException.class,()->tracker.editApplication(A,orphanApp.getId(),appRequest));
            var pRequest=new LocalPortfolioService.Request("Fictional new project","Local fixture",List.of("Java"),"PLANNED",null,null);
            var newProject=portfolio.create(A,pRequest);assertEquals(fresh.getId(),projects.findById(newProject.id()).orElseThrow().getOwnerAccountId());
            assertEquals("Fictional new project",portfolio.get(A,newProject.id()).projectName());
            assertEquals("Fictional new project",portfolio.update(A,newProject.id(),pRequest).projectName());
            var newApp=tracker.addApplication(appRequest);assertEquals(fresh.getId(),apps.findById(newApp.getId()).orElseThrow().getOwnerAccountId());
            appRequest.setStatus("APPLIED");assertEquals("APPLIED",tracker.editApplication(A,newApp.getId(),appRequest).getStatus());
            assertTrue(projects.findById(orphanProject.getId()).isPresent());assertEquals("SAVED",apps.findById(orphanApp.getId()).orElseThrow().getStatus());
            // Real Mongo BSON mapping must preserve exact revision identity from
            // creation through immediate review/list and idempotent retry.
            var archive=new ResumePortfolioService(db,profiles,users,resumes);
            String archiveId=java.util.UUID.randomUUID().toString();
            byte[] archiveBytes;
            try(var doc=new PDDocument();var out=new ByteArrayOutputStream()){
                var page=new PDPage();doc.addPage(page);
                try(var stream=new PDPageContentStream(doc,page)){
                    stream.beginText();
                    stream.setFont(new org.apache.pdfbox.pdmodel.font.PDType1Font(org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA),12);
                    stream.newLineAtOffset(50,720);
                    stream.showText("Fictional portfolio resume");
                    stream.endText();
                }
                doc.save(out);
                archiveBytes=out.toByteArray();
            }
            var initial=archive.create(A,new MockMultipartFile("file","archive.pdf","application/pdf",archiveBytes.clone()),"Fictional archive",archiveId);
            var archived=archive.review(A,archiveId,"");
            assertEquals("READY",archived.status());
            assertEquals(initial.uploadedAt(),archived.uploadedAt());
            assertEquals(initial.fileName(),archived.fileName());
            assertEquals(initial,archive.list(A).get(0));
            assertEquals(initial,archive.create(A,new MockMultipartFile("file","archive.pdf","application/pdf",archiveBytes.clone()),"Fictional archive",archiveId));
            archive.delete(A,archiveId);
            // Actual legacy null-owner query and conditional edit keep owner unbound.
            OwnerTestContext.bind(users.findByEmail(B).orElseThrow());
            Project legacy=projects.insert(Project.builder().email(B).projectName("Legacy project").portfolioStatus("PLANNED").build());
            portfolio.update(B,legacy.getId(),pRequest);assertNull(projects.findById(legacy.getId()).orElseThrow().getOwnerAccountId());
            OwnerTestContext.bind(fresh);
            profileService.updateProfile(A,com.careeros.careeros_backend.dto.StudentProfileRequest.builder().email(A).fullName("New fictional").dreamRole("Backend Developer").exploring(false).skills(List.of("Java")).build());
            var gapRepo=repositories.getRepository(SkillGapAnalysisRepository.class);var gap=new LocalSkillGapService(profiles,gapRepo,db);
            var firstGap=gap.save(A);assertEquals("READY",firstGap.getAnalysisStatus());assertEquals(fresh.getId(),gapRepo.findByEmail(A).orElseThrow().getOwnerAccountId());
            assertTrue(gap.save(A).getSaved()); // actual conditional non-upserting report replacement
            var steps=repositories.getRepository(LocalRoadmapCompletionRepository.class);var roadmap=new LocalRoadmapService(gap,steps);
            var plan=roadmap.get(A);var checked=roadmap.update(A,new LocalRoadmapService.ProgressRequest(plan.planToken(),plan.milestones().get(0).id(),true));
            assertEquals(1,checked.completedCount());assertEquals(fresh.getId(),steps.findAll().stream().filter(r->A.equals(r.email())).findFirst().orElseThrow().ownerAccountId());
            assertFalse(privacy.export(A).toString().contains("Old private"));
        }finally{OwnerTestContext.clear();}
    }
    private static Document row(String account){return new Document("email",account).append("synthetic",true);}
    private static long count(MongoTemplate db,String collection,String account){return db.getCollection(collection).countDocuments(new Document("email",account));}
    private static MockMultipartFile pdf() throws Exception{
        try(var doc=new PDDocument();var out=new ByteArrayOutputStream()){
            doc.addPage(new PDPage());doc.save(out);return new MockMultipartFile("file","fictional.pdf","application/pdf",out.toByteArray());
        }
    }
}

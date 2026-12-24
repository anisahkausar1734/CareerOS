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
            var repositories=new MongoRepositoryFactory(db);
            var resumes=repositories.getRepository(ResumeRepository.class);
            var profiles=repositories.getRepository(StudentProfileRepository.class);
            var users=repositories.getRepository(UserRepository.class);
            var passwords=new BCryptPasswordEncoder(4);
            var lifecycle=new ResumePrivacyLifecycle(db);
            var service=new ResumeService(resumes,lifecycle);
            var privacy=new LocalPrivacyService(db,users,passwords,true);
            for(String account:List.of(A,B)){
                users.insert(User.builder().email(account).fullName("Fictional").role("STUDENT").isActive(true).isEmailVerified(true).authVersion(0L).password(passwords.encode("synthetic-only-password")).build());
                profiles.insert(StudentProfile.builder().email(account).fullName("Fictional").studentId("SAMPLE").phoneNumber("000000").hasResume(true).resumeAnalysisCompleted(true).build());
                service.uploadResume(account,pdf());
                for(String collection:ResumePrivacyLifecycle.RETIRED)db.getCollection(collection).insertOne(row(account));
                for(String collection:List.of("projects","applications","local_roadmap_completions","interview_sessions"))db.getCollection(collection).insertOne(row(account));
                db.getCollection("skill_gap_analysis").insertOne(row(account).append("resumeConsidered",account.equals(B)).append("rubricVersion",RoleSkillRubric.VERSION));
            }
            var profileService=new StudentProfileService(profiles,resumes);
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
            assertTrue(privacy.erase(A,"synthetic-only-password","DELETE MY ACCOUNT"));
            assertTrue(users.findByEmail(A).isEmpty());assertTrue(users.findByEmail(B).isPresent());
            for(String collection:LocalPrivacyService.OWNED)assertEquals(0,count(db,collection,A));
            assertTrue(resumes.existsByEmailAndPdfBytesIsNotNull(B));
        }
    }
    private static Document row(String account){return new Document("email",account).append("synthetic",true);}
    private static long count(MongoTemplate db,String collection,String account){return db.getCollection(collection).countDocuments(new Document("email",account));}
    private static MockMultipartFile pdf() throws Exception{
        try(var doc=new PDDocument();var out=new ByteArrayOutputStream()){
            doc.addPage(new PDPage());doc.save(out);return new MockMultipartFile("file","fictional.pdf","application/pdf",out.toByteArray());
        }
    }
}

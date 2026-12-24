package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.ResumeResponse;
import com.careeros.careeros_backend.exception.ResumeNotFoundException;
import com.careeros.careeros_backend.model.Resume;
import com.careeros.careeros_backend.repository.ResumeRepository;

import lombok.RequiredArgsConstructor;
import com.careeros.careeros_backend.security.OwnerScope;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import java.io.IOException;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
public class ResumeService {
    private final ResumeRepository resumeRepository;
    private final ResumePrivacyLifecycle privacy;
    private final MongoTemplate mongo;
    // Bounded per-process stripes serialize explicit upload/delete for the same account.
    // This is not a distributed erasure/mutation fence; real-student release stays closed.
    private static final Object[] LOCKS = new Object[64];
    static { java.util.Arrays.setAll(LOCKS, i -> new Object()); }
    private static Object lock(String owner) { return LOCKS[Math.floorMod(owner.hashCode(), LOCKS.length)]; }
    public static final int MAX_BYTES = 2 * 1024 * 1024;
    public ResumeResponse uploadResume(String email, MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > MAX_BYTES)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload one nonempty PDF (maximum 2 MB)");
        if (!"application/pdf".equalsIgnoreCase(file.getContentType())) throw invalidPdf();
        byte[] bytes;
        String resumeText;
        try {
            bytes = file.getBytes();
            if (bytes.length > MAX_BYTES || bytes.length < 5 || !new String(bytes, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-")) throw invalidPdf();
            try (PDDocument document = Loader.loadPDF(bytes)) {
                if (document.isEncrypted() || document.getNumberOfPages() < 1 || document.getNumberOfPages() > 10) throw invalidPdf();
                PDFTextStripper stripper = new PDFTextStripper();
                stripper.setStartPage(1); stripper.setEndPage(document.getNumberOfPages());
                resumeText = stripper.getText(document);
                if (resumeText.length() > 100000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Resume has too much extracted text");
            }
        } catch (IOException | IllegalArgumentException ex) { throw invalidPdf(); }
        var owner=OwnerScope.require(email);
        synchronized(lock(owner.accountId())) {
            privacy.clearRetiredArtifacts(email);
            Resume resume = OwnedStudentRecords.resume(resumeRepository,email).orElseGet(() -> Resume.builder().email(owner.email()).ownerAccountId(owner.accountId()).build());
            // Never publish a Cloudinary URL or retain the original (potentially identifying) upload filename.
            resume.setResumeFileName("resume.pdf"); resume.setResumeUrl(null); resume.setPdfBytes(bytes);
            resume.setResumeText(resumeText); resume.setUploadedAt(LocalDateTime.now());
            Resume saved;
            if(resume.getId()==null){
                try{saved=resumeRepository.insert(resume);}catch(DuplicateKeyException blocked){throw OwnedStudentRecords.conflict();}
            }else{
                Update change=new Update().set("resumeFileName","resume.pdf").set("resumeUrl",null).set("pdfBytes",bytes)
                    .set("resumeText",resumeText).set("uploadedAt",resume.getUploadedAt());
                saved=mongo.findAndModify(OwnedStudentRecords.exactRow(email,resume.getId(),resume.getOwnerAccountId()),change,
                    FindAndModifyOptions.options().returnNew(true),Resume.class);
                if(saved==null)throw OwnedStudentRecords.conflict();
            }
            privacy.syncProfileFlags(email,true);
            return map(saved);
        }
    }
    public ResumeResponse getResume(String email) { return map(find(email)); }
    public byte[] download(String email) { Resume resume = find(email); if (resume.getPdfBytes()==null) throw missing(); return resume.getPdfBytes(); }
    /** Idempotent owner-requested deletion: also removes orphaned retired artifacts
     * when no current PDF remains. A failed cleanup is not reported as successful;
     * the same request can be retried. */
    public void deleteResume(String email) {
        var owner=OwnerScope.require(email);
        synchronized(lock(owner.accountId())) {
            privacy.clearRetiredArtifacts(email);
            if(!mongo.remove(Query.query(OwnedStudentRecords.criteria(owner)),Resume.class).wasAcknowledged())
                throw new IllegalStateException("Private deletion could not be confirmed");
            privacy.syncProfileFlags(email,false);
        }
    }
    private Resume find(String email) { return OwnedStudentRecords.resume(resumeRepository,email).orElseThrow(ResumeService::missing); }
    private static ResumeNotFoundException missing() { return new ResumeNotFoundException("Resume not found; please re-upload privately"); }
    private static ResponseStatusException invalidPdf() { return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload a readable, unencrypted PDF of up to 10 pages"); }
    private ResumeResponse map(Resume r) {
        // Old external URLs are intentionally no longer returned; users must re-upload privately.
        if (r.getPdfBytes() == null) throw missing();
        return ResumeResponse.builder().email(r.getEmail()).resumeFileName("resume.pdf").resumeUrl("/api/resumes/file").uploadedAt(r.getUploadedAt()).build();
    }
}

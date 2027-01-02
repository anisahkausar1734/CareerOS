package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.ResumeResponse;
import com.careeros.careeros_backend.exception.ResumeNotFoundException;
import com.careeros.careeros_backend.model.Resume;
import com.careeros.careeros_backend.model.ResumePortfolioRecord;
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
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ResumeService {
    private final ResumeRepository resumeRepository;
    private final ResumePrivacyLifecycle privacy;
    private final MongoTemplate mongo;
    // Bounded per-process stripes serialize explicit upload/delete for the same account.
    // This is not a distributed erasure/mutation fence; real-student release stays closed.
    public static final int MAX_BYTES = 2 * 1024 * 1024;
    static final int MAX_EXTRACTED_CHARS = 100000;
    static boolean usableText(String text){return text!=null&&text.codePoints().anyMatch(Character::isLetter);}
    public ResumeResponse uploadResume(String email, MultipartFile file) {return uploadResume(email,file,false);}
    public ResumeResponse uploadResume(String email, MultipartFile file,boolean initialOnly) {
        return uploadResume(email,file,initialOnly,null);
    }
    public ResumeResponse uploadResume(String email, MultipartFile file,boolean initialOnly,String expectedUploadedAt) {
        var owner=OwnerScope.require(email);
        LocalDateTime expected=revision(expectedUploadedAt);
        if(initialOnly&&expected!=null)throw invalidRevision();
        var extraction=ResumePdfExtractor.parse(file,false);
        byte[] bytes=extraction.bytes();
        synchronized(ResumeMutationLocks.lock(owner.accountId())) {
            Resume resume = OwnedStudentRecords.resume(resumeRepository,email).orElseGet(() -> Resume.builder().email(owner.email()).ownerAccountId(owner.accountId()).build());
            byte[] previous=resume.getPdfBytes();
            if(initialOnly&&previous!=null&&previous.length>0)throw initialConflict();
            if(expected!=null&&(resume.getId()==null||previous==null||previous.length==0||!expected.equals(resume.getUploadedAt())))throw changed();
            if(expected!=null&&Arrays.equals(previous,bytes))return map(resume); // identical replacement cannot invalidate data
            if((initialOnly||expected!=null)&&alreadyArchived(owner,bytes))throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,"This PDF is already saved as an additional resume. Review that version instead.");
            privacy.clearRetiredArtifacts(email);
            // Private display basename only, never a Cloudinary URL or filesystem path.
            resume.setResumeFileName(ResumeFileNames.safe(file.getOriginalFilename())); resume.setResumeUrl(null); resume.setPdfBytes(bytes);
            resume.setResumeText(extraction.text()); resume.setPageCount(extraction.pageCount()); resume.setPagesWithUsableText(extraction.pagesWithUsableText());
            LocalDateTime now=LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
            if(expected!=null&&!now.isAfter(expected))now=expected.plus(1,ChronoUnit.MILLIS);
            resume.setUploadedAt(now);
            Resume saved;
            if(resume.getId()==null){
                try{saved=resumeRepository.insert(resume);}catch(DuplicateKeyException blocked){throw OwnedStudentRecords.conflict();}
            }else{
                Update change=new Update().set("resumeFileName",resume.getResumeFileName()).set("resumeUrl",null).set("pdfBytes",bytes)
                    .set("resumeText",extraction.text()).set("pageCount",extraction.pageCount()).set("pagesWithUsableText",extraction.pagesWithUsableText()).set("uploadedAt",resume.getUploadedAt());
                Query exact=OwnedStudentRecords.exactRow(email,resume.getId(),resume.getOwnerAccountId());
                if(expected!=null)exact.addCriteria(Criteria.where("uploadedAt").is(expected).and("pdfBytes").is(previous));
                else if(initialOnly)exact.addCriteria(Criteria.where("pdfBytes").is(previous));
                saved=mongo.findAndModify(exact,change,
                    FindAndModifyOptions.options().returnNew(true),Resume.class);
                if(saved==null)throw expected!=null?changed():initialOnly?initialConflict():OwnedStudentRecords.conflict();
            }
            privacy.syncProfileFlags(email,true);
            return map(saved);
        }
    }
    public ResumeResponse getResume(String email) { return map(find(email)); }
    public byte[] download(String email) { Resume resume = find(email); if (resume.getPdfBytes()==null||resume.getPdfBytes().length==0) throw missing(); return resume.getPdfBytes(); }
    public ResumeEditableSource.Result editable(String email,String revision){
        Resume resume=find(email);return ResumeEditableSource.stored(resume.getPdfBytes(),resume.getUploadedAt(),revision);
    }
    /** Idempotent owner-requested deletion: also removes orphaned retired artifacts
     * when no current PDF remains. A failed cleanup is not reported as successful;
     * the same request can be retried. */
    public void deleteResume(String email) {deleteResume(email,null);}
    public void deleteResume(String email,String expectedUploadedAt) {
        var owner=OwnerScope.require(email);
        LocalDateTime expected=revision(expectedUploadedAt);
        synchronized(ResumeMutationLocks.lock(owner.accountId())) {
            Query deletion=Query.query(OwnedStudentRecords.criteria(owner));
            if(expected!=null){
                Resume current=OwnedStudentRecords.resume(resumeRepository,email).orElseThrow(ResumeService::changed);
                if(current.getPdfBytes()==null||current.getPdfBytes().length==0||!expected.equals(current.getUploadedAt()))throw changed();
                deletion=OwnedStudentRecords.exactRow(email,current.getId(),current.getOwnerAccountId())
                    .addCriteria(Criteria.where("uploadedAt").is(expected).and("pdfBytes").is(current.getPdfBytes()));
            }
            privacy.clearRetiredArtifacts(email);
            var result=mongo.remove(deletion,Resume.class);
            if(!result.wasAcknowledged())throw new IllegalStateException("Private deletion could not be confirmed");
            if(expected!=null&&result.getDeletedCount()!=1)throw changed();
            privacy.syncProfileFlags(email,false);
        }
    }
    private static LocalDateTime revision(String value){
        if(value==null)return null;
        if(value.length()>50||value.isBlank()||!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}(?:\\.[0-9]{1,9})?"))throw invalidRevision();
        try{return LocalDateTime.parse(value);}catch(java.time.format.DateTimeParseException malformed){throw invalidRevision();}
    }
    private static ResponseStatusException invalidRevision(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a valid current Resume revision.");}
    private static ResponseStatusException changed(){return new ResponseStatusException(HttpStatus.CONFLICT,"The current Resume changed. Refresh the portfolio before replacing or deleting it.");}
    private boolean alreadyArchived(OwnerScope.Identity owner,byte[] bytes){
        Query q=Query.query(org.springframework.data.mongodb.core.query.Criteria.where("email").is(owner.email()).and("ownerAccountId").is(owner.accountId()))
            .limit(ResumePortfolioService.MAX_ADDITIONAL+1);
        q.fields().include("email").include("ownerAccountId").include("pdfBytes");
        var rows=mongo.find(q,ResumePortfolioRecord.class);
        if(rows.size()>ResumePortfolioService.MAX_ADDITIONAL||rows.stream().anyMatch(r->!owner.email().equals(r.getEmail())||!owner.accountId().equals(r.getOwnerAccountId())))
            throw OwnedStudentRecords.conflict();
        return rows.stream().anyMatch(r->java.util.Arrays.equals(bytes,r.getPdfBytes()));
    }
    private Resume find(String email) { return OwnedStudentRecords.resume(resumeRepository,email).orElseThrow(ResumeService::missing); }
    private static org.springframework.web.server.ResponseStatusException initialConflict(){return new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,"A primary resume is already saved. Review that version or explicitly add another.");}
    private static ResumeNotFoundException missing() { return new ResumeNotFoundException("Resume not found; please re-upload privately"); }
    private ResumeResponse map(Resume r) {
        // Old external URLs are intentionally no longer returned; users must re-upload privately.
        if (r.getPdfBytes() == null||r.getPdfBytes().length==0) throw missing();
        return ResumeResponse.builder().email(r.getEmail()).resumeFileName(ResumeFileNames.safe(r.getResumeFileName())).resumeUrl("/api/resumes/file").uploadedAt(r.getUploadedAt()).build();
    }
}

package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Resume;
import com.careeros.careeros_backend.model.ResumePortfolioRecord;
import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.repository.ResumeRepository;
import com.careeros.careeros_backend.security.OwnerScope;
import com.careeros.careeros_backend.skillgap.RoleSkillRubric;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** Local-only additional versions. Fixed deterministic internal slots make the
 * storage cap atomic even on simultaneous inserts. The local process mutex
 * serializes same-operation retries and deletion; not a distributed erasure fence. */
@Service
@RequiredArgsConstructor
public class ResumePortfolioService {
    public static final int MAX_ADDITIONAL=3;
    private static final Pattern UUID4=Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");
    private final MongoTemplate mongo;
    private final StudentProfileRepository profiles;
    private final UserRepository users;
    private final ResumeRepository resumes;
    public record Metadata(String recordId,String label,LocalDateTime uploadedAt,Integer pageCount,Integer pagesWithUsableText,boolean textAvailable,String fileName,String kind,Long refinementRevision,LocalDateTime updatedAt){
        public Metadata(String recordId,String label,LocalDateTime uploadedAt,Integer pageCount,Integer pagesWithUsableText,boolean textAvailable,String fileName){
            this(recordId,label,uploadedAt,pageCount,pagesWithUsableText,textAvailable,fileName,"PDF",null,null);
        }
        public boolean refined(){return RefinedResumeData.KIND.equals(kind);}
        public Metadata(String recordId,String label,LocalDateTime uploadedAt,Integer pageCount,Integer pagesWithUsableText,boolean textAvailable){
            this(recordId,label,uploadedAt,pageCount,pagesWithUsableText,textAvailable,"resume.pdf");
        }
    }
    private static Criteria scope(OwnerScope.Identity owner){return Criteria.where("email").is(owner.email()).and("ownerAccountId").is(owner.accountId());}
    private static Query specific(OwnerScope.Identity owner,String id){return Query.query(scope(owner).and("recordId").is(id));}
    private static boolean owned(OwnerScope.Identity owner,ResumePortfolioRecord row){
        return row!=null&&owner.email().equals(row.getEmail())&&owner.accountId().equals(row.getOwnerAccountId());
    }
    private static Query metadataQuery(OwnerScope.Identity owner){
        Query q=Query.query(scope(owner)).with(Sort.by(Sort.Direction.DESC,"uploadedAt")).limit(MAX_ADDITIONAL+1);
        q.fields().include("email").include("ownerAccountId").include("recordId").include("label")
            .include("uploadedAt").include("pageCount").include("pagesWithUsableText").include("fileName")
            .include("kind").include("refinementRevision").include("refinementUpdatedAt");
        return q;
    }
    public List<Metadata> list(String email){
        var owner=OwnerScope.require(email);
        var rows=mongo.find(metadataQuery(owner),ResumePortfolioRecord.class);
        if(rows.size()>MAX_ADDITIONAL||rows.stream().anyMatch(row->!owned(owner,row)||!validId(row.getRecordId())))throw conflict();
        return rows.stream().map(ResumePortfolioService::metadata).toList();
    }
    public Metadata create(String email,MultipartFile file,String rawLabel,String operationId){
        var owner=OwnerScope.require(email);
        requireId(operationId);
        String fileName=ResumeFileNames.safe(file==null?null:file.getOriginalFilename());
        String label=label(rawLabel,fileName);
        var parsed=ResumePdfExtractor.parse(file,false);
        try{
            synchronized(ResumeMutationLocks.lock(owner.accountId())){
                fresh(owner);
                Metadata previous=retry(owner,operationId,label,parsed.bytes());
                if(previous!=null)return previous;
                if(OwnedStudentRecords.resume(resumes,email).map(Resume::getPdfBytes).filter(bytes->Arrays.equals(bytes,parsed.bytes())).isPresent())
                    throw new ResponseStatusException(HttpStatus.CONFLICT,"This PDF is already saved as your current primary resume. Review that version instead.");
                Metadata duplicate=existingContent(owner,parsed.bytes());
                if(duplicate!=null)return duplicate;
                for(int n=1;n<=MAX_ADDITIONAL;n++){
                    // Never upsert or reuse an owner-independent row. An active
                    // operation UUID is stable across network retries.
                    var row=ResumePortfolioRecord.builder().id(owner.accountId()+":"+n).email(owner.email()).ownerAccountId(owner.accountId())
                        // Mongo BSON Date stores milliseconds. Bind the creation response to
                        // exactly the revision returned by later reads, not JVM nanoseconds.
                        .recordId(operationId).label(label).fileName(fileName).uploadedAt(LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS)).pageCount(parsed.pageCount())
                        .pagesWithUsableText(parsed.pagesWithUsableText()).resumeText(parsed.text()).pdfBytes(parsed.bytes()).build();
                    try{ return metadata(mongo.insert(row)); }
                    catch(DuplicateKeyException occupied){
                        previous=retry(owner,operationId,label,parsed.bytes());
                        if(previous!=null)return previous;
                        duplicate=existingContent(owner,parsed.bytes());
                        if(duplicate!=null)return duplicate;
                        fresh(owner);
                    }
                }
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Three additional resume versions are already saved. Delete one explicitly before adding another.");
            }
        }finally{Arrays.fill(parsed.bytes(),(byte)0);}
    }
    /** One canonical editable version occupies an ordinary additional portfolio slot. */
    public Metadata createRefined(String email,RefinedResumeData.SaveRequest request){
        var owner=OwnerScope.require(email);
        var content=RefinedResumeData.content(request);String label=RefinedResumeData.label(request);
        requireId(request.operationId());
        if(request.expectedRevision()!=null)throw RefinedResumeData.invalid();
        synchronized(ResumeMutationLocks.lock(owner.accountId())){
            fresh(owner);
            Metadata prior=retryRefined(owner,request.operationId(),label,content);
            if(prior!=null)return prior;
            Metadata duplicate=existingRefined(owner,content,null);
            if(duplicate!=null)return duplicate;
            if(list(email).size()>=MAX_ADDITIONAL)throw fullRefinement();
            for(int n=1;n<=MAX_ADDITIONAL;n++){
                LocalDateTime now=LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
                var row=ResumePortfolioRecord.builder().id(owner.accountId()+":"+n).email(owner.email()).ownerAccountId(owner.accountId())
                    .recordId(request.operationId()).label(label).kind(RefinedResumeData.KIND).uploadedAt(now).refinementUpdatedAt(now)
                    .refinementRevision(1L).resumeText(content.text()).refinementTemplate(content.template()).refinementFontFamily(content.fontFamily())
                    .refinementBodySize(content.bodySize()).refinementHeading(content.heading()).build();
                try{return metadata(mongo.insert(row));}
                catch(DuplicateKeyException occupied){
                    prior=retryRefined(owner,request.operationId(),label,content);if(prior!=null)return prior;
                    duplicate=existingRefined(owner,content,null);if(duplicate!=null)return duplicate;
                    fresh(owner);
                }
            }
            throw fullRefinement();
        }
    }
    public RefinedResumeData.View getRefined(String email,String id){
        var row=find(OwnerScope.require(email),id);
        return new RefinedResumeData.View(metadata(requireRefined(row)),refinedContent(row));
    }
    public Metadata updateRefined(String email,String id,RefinedResumeData.SaveRequest request){
        var owner=OwnerScope.require(email);var content=RefinedResumeData.content(request);String label=RefinedResumeData.label(request);
        if(request.operationId()!=null||!RefinedResumeData.validRevision(request.expectedRevision()))throw RefinedResumeData.invalid();
        synchronized(ResumeMutationLocks.lock(owner.accountId())){
            fresh(owner);var row=requireRefined(find(owner,id));
            long expected=request.expectedRevision(),actual=row.getRefinementRevision();
            boolean unchanged=label.equals(row.getLabel())&&content.equals(refinedContent(row));
            if(unchanged&&(actual==expected||actual==expected+1))return metadata(row); // safe retry of identical edit
            if(actual!=expected||actual>=RefinedResumeData.MAX_REVISION)throw conflict();
            if(existingRefined(owner,content,id)!=null)throw new ResponseStatusException(HttpStatus.CONFLICT,"An identical refined version is already saved. Open it instead.");
            Query q=refinedRevision(owner,id,expected);
            var changed=mongo.findAndModify(q,new Update().set("label",label).set("resumeText",content.text())
                .set("refinementTemplate",content.template()).set("refinementFontFamily",content.fontFamily()).set("refinementBodySize",content.bodySize())
                .set("refinementHeading",content.heading()).set("refinementUpdatedAt",LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS))
                .inc("refinementRevision",1L),FindAndModifyOptions.options().returnNew(true),ResumePortfolioRecord.class);
            if(!owned(owner,changed)||!id.equals(changed.getRecordId())||!Objects.equals(changed.getRefinementRevision(),expected+1))throw conflict();
            return metadata(requireRefined(changed));
        }
    }
    public void deleteRefined(String email,String id,Long expected){
        var owner=OwnerScope.require(email);if(!RefinedResumeData.validRevision(expected))throw RefinedResumeData.invalid();
        synchronized(ResumeMutationLocks.lock(owner.accountId())){
            fresh(owner);requireRefined(find(owner,id));
            var removed=mongo.remove(refinedRevision(owner,id,expected),ResumePortfolioRecord.class);
            if(!removed.wasAcknowledged()||removed.getDeletedCount()!=1)throw conflict();
        }
    }
    private static ResponseStatusException fullRefinement(){return new ResponseStatusException(HttpStatus.CONFLICT,"Three additional Resume versions are already saved. Delete one explicitly before saving another.");}
    private static Query refinedRevision(OwnerScope.Identity owner,String id,long revision){
        return specific(owner,id).addCriteria(Criteria.where("kind").is(RefinedResumeData.KIND).and("refinementRevision").is(revision));
    }
    private Metadata retryRefined(OwnerScope.Identity owner,String id,String label,RefinedResumeData.Content content){
        var row=mongo.findOne(specific(owner,id),ResumePortfolioRecord.class);
        if(row==null)return null;
        if(!owned(owner,row)||!id.equals(row.getRecordId())||!isRefined(row)||!label.equals(row.getLabel())||!content.equals(refinedContent(row)))throw conflict();
        return metadata(row);
    }
    private Metadata existingRefined(OwnerScope.Identity owner,RefinedResumeData.Content content,String exclude){
        Query q=metadataQuery(owner);q.fields().include("resumeText").include("refinementTemplate").include("refinementFontFamily").include("refinementBodySize").include("refinementHeading");
        var rows=mongo.find(q,ResumePortfolioRecord.class);
        if(rows.size()>MAX_ADDITIONAL||rows.stream().anyMatch(row->!owned(owner,row)||!validId(row.getRecordId())))throw conflict();
        return rows.stream().filter(row->isRefined(row)&&!row.getRecordId().equals(exclude)&&content.equals(refinedContent(row)))
            .findFirst().map(ResumePortfolioService::metadata).orElse(null);
    }
    private static boolean isRefined(ResumePortfolioRecord row){return RefinedResumeData.KIND.equals(row.getKind());}
    private static ResumePortfolioRecord requireRefined(ResumePortfolioRecord row){
        if(!isRefined(row))throw missing();
        if(!RefinedResumeData.validRevision(row.getRefinementRevision())||row.getRefinementUpdatedAt()==null||row.getUploadedAt()==null||row.getPdfBytes()!=null)throw conflict();
        return row;
    }
    private static RefinedResumeData.Content refinedContent(ResumePortfolioRecord row){
        try{return RefinedResumeData.checked(row.getResumeText(),row.getRefinementTemplate(),row.getRefinementFontFamily(),row.getRefinementBodySize(),row.getRefinementHeading(),false);}
        catch(ResponseStatusException invalid){throw conflict();}
    }
    private static ResumePortfolioRecord requirePdf(ResumePortfolioRecord row){
        if(isRefined(row)||row.getKind()!=null&&!"PDF".equals(row.getKind()))throw missing();
        return row;
    }
    public LocalResumeReviewService.Review review(String email,String id,String requestedRole){
        var owner=OwnerScope.require(email);
        String chosen=role(requestedRole);
        ResumePortfolioRecord row=requirePdf(find(owner,id));
        StudentProfile profile=OwnedStudentRecords.profile(profiles,email).orElse(null);
        String stage=profile==null||profile.getCurrentYear()==null?"Not provided":profile.getCurrentYear();
        String role=chosen!=null?chosen:profile==null||profile.getDreamRole()==null?"":profile.getDreamRole().strip();
        Resume readOnly=Resume.builder().pdfBytes(row.getPdfBytes()).resumeText(row.getResumeText())
            .resumeFileName(ResumeFileNames.safe(row.getFileName())).uploadedAt(row.getUploadedAt()).pageCount(row.getPageCount()).pagesWithUsableText(row.getPagesWithUsableText()).build();
        return LocalResumeReviewService.reviewDocument(readOnly,profile,role,stage,true);
    }
    /** Exact saved PDF evidence, without reading profile or altering the record. */
    LocalResumeReviewService.Review neutralAiReview(String email,String id,LocalDateTime version){
        var row=requirePdf(find(OwnerScope.require(email),id));
        if(!version.equals(row.getUploadedAt()))throw AiFeatureContext.changed();
        Resume readOnly=Resume.builder().pdfBytes(row.getPdfBytes()).resumeText(row.getResumeText())
            .uploadedAt(row.getUploadedAt()).pageCount(row.getPageCount()).pagesWithUsableText(row.getPagesWithUsableText()).build();
        return LocalResumeReviewService.reviewDocument(readOnly,null,"","Not provided",false);
    }
    public byte[] download(String email,String id){
        ResumePortfolioRecord row=requirePdf(find(OwnerScope.require(email),id));
        if(row.getPdfBytes()==null||row.getPdfBytes().length==0)throw missing();
        return row.getPdfBytes();
    }
    public ResumeEditableSource.Result editable(String email,String id,String revision){
        ResumePortfolioRecord row=requirePdf(find(OwnerScope.require(email),id));return ResumeEditableSource.stored(row.getPdfBytes(),row.getUploadedAt(),revision);
    }
    public void delete(String email,String id){
        var owner=OwnerScope.require(email);
        requireId(id);
        synchronized(ResumeMutationLocks.lock(owner.accountId())){
            fresh(owner);
            var result=mongo.remove(specific(owner,id).addCriteria(Criteria.where("kind").ne(RefinedResumeData.KIND)),ResumePortfolioRecord.class);
            if(!result.wasAcknowledged()||result.getDeletedCount()>1)throw conflict();
            // Missing or foreign record is indistinguishable; idempotent delete.
        }
    }
    private void fresh(OwnerScope.Identity owner){
        if(users.findById(owner.accountId()).filter(owner::matches).isEmpty())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Verified account changed. Sign in again.");
    }
    private Metadata existingContent(OwnerScope.Identity owner,byte[] bytes){
        Query q=metadataQuery(owner);q.fields().include("pdfBytes");
        var rows=mongo.find(q,ResumePortfolioRecord.class);
        if(rows.size()>MAX_ADDITIONAL||rows.stream().anyMatch(row->!owned(owner,row)||!validId(row.getRecordId())))throw conflict();
        return rows.stream().filter(row->Arrays.equals(bytes,row.getPdfBytes())).findFirst().map(ResumePortfolioService::metadata).orElse(null);
    }
    private Metadata retry(OwnerScope.Identity owner,String id,String label,byte[] bytes){
        ResumePortfolioRecord previous=mongo.findOne(specific(owner,id),ResumePortfolioRecord.class);
        if(previous==null)return null;
        if(!owned(owner,previous)||!id.equals(previous.getRecordId())||!label.equals(previous.getLabel())||!Arrays.equals(bytes,previous.getPdfBytes()))throw conflict();
        return metadata(previous);
    }
    private ResumePortfolioRecord find(OwnerScope.Identity owner,String id){
        requireId(id);
        ResumePortfolioRecord row=mongo.findOne(specific(owner,id),ResumePortfolioRecord.class);
        if(!owned(owner,row)||!id.equals(row.getRecordId()))throw missing();
        return row;
    }
    private static Metadata metadata(ResumePortfolioRecord row){
        if(isRefined(row)){
            requireRefined(row);
            return new Metadata(row.getRecordId(),row.getLabel(),row.getUploadedAt(),null,null,true,null,RefinedResumeData.KIND,row.getRefinementRevision(),row.getRefinementUpdatedAt());
        }
        if(row.getKind()!=null&&!"PDF".equals(row.getKind()))throw conflict();
        return new Metadata(row.getRecordId(),row.getLabel(),row.getUploadedAt(),row.getPageCount(),row.getPagesWithUsableText(),
            row.getPagesWithUsableText()!=null&&row.getPagesWithUsableText()>0,ResumeFileNames.safe(row.getFileName()));
    }
    private static boolean validId(String value){return value!=null&&UUID4.matcher(value).matches();}
    private static void requireId(String value){if(!validId(value))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Use a valid private version identifier.");}
    private static String label(String value,String fileName){
        if(value==null||value.length()>80||value.codePoints().anyMatch(c->Character.isISOControl(c)||Character.getType(c)==Character.FORMAT||(c>=0xD800&&c<=0xDFFF)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter an optional short version label (up to 80 characters).");
        if(value.isBlank()){
            String stem=fileName.substring(0,fileName.length()-4);
            int length=Math.min(80,stem.length());
            if(length<stem.length()&&Character.isHighSurrogate(stem.charAt(length-1)))length--;
            return stem.substring(0,length).strip();
        }
        return value.strip();
    }
    private static String role(String value){
        if(value==null)return null;
        if(value.length()>80||value.codePoints().anyMatch(Character::isISOControl))throw badRole();
        return value.isBlank()?"":RoleSkillRubric.resolve(value).orElseThrow(ResumePortfolioService::badRole).label();
    }
    private static ResponseStatusException badRole(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a supported review role, or general document review.");}
    private static ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Private resume version not found.");}
    private static ResponseStatusException conflict(){return new ResponseStatusException(HttpStatus.CONFLICT,"Private resume version changed. Refresh and try again.");}
}

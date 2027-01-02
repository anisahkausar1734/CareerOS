package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.*;
import com.mongodb.client.result.DeleteResult;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.*;
import org.bson.Document;
import org.junit.jupiter.api.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.mongodb.core.query.UpdateDefinition;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.io.ByteArrayOutputStream;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ResumePortfolioServiceTest {
    final MongoTemplate db=mock(MongoTemplate.class);
    final StudentProfileRepository profiles=mock(StudentProfileRepository.class);
    final UserRepository users=mock(UserRepository.class);
    final ResumeRepository resumes=mock(ResumeRepository.class);
    final ResumePortfolioService service=new ResumePortfolioService(db,profiles,users,resumes);
    final User a=owner("owner-a","a@example.test"),b=owner("owner-b","b@example.test");
    final Map<String,ResumePortfolioRecord> records=new ConcurrentHashMap<>();
    static User owner(String id,String mail){return User.builder().id(id).email(mail).isActive(true).ownershipSchema(1).authVersion(0L).build();}
    static String operation(){return UUID.randomUUID().toString();}
    static boolean matches(ResumePortfolioRecord row,Document q){
        return row.getEmail().equals(q.get("email"))&&row.getOwnerAccountId().equals(q.get("ownerAccountId"))
            &&(!q.containsKey("recordId")||row.getRecordId().equals(q.get("recordId")))
            &&(!q.containsKey("kind")||(q.get("kind") instanceof Document op&&op.containsKey("$ne")?!Objects.equals(row.getKind(),op.get("$ne")):Objects.equals(row.getKind(),q.get("kind"))))
            &&(!q.containsKey("refinementRevision")||Objects.equals(row.getRefinementRevision(),q.get("refinementRevision")));
    }
    static ResumePortfolioRecord copy(ResumePortfolioRecord row){
        return ResumePortfolioRecord.builder().id(row.getId()).email(row.getEmail()).ownerAccountId(row.getOwnerAccountId())
            .recordId(row.getRecordId()).label(row.getLabel()).fileName(row.getFileName()).uploadedAt(row.getUploadedAt()).pageCount(row.getPageCount())
             .pagesWithUsableText(row.getPagesWithUsableText()).resumeText(row.getResumeText()).pdfBytes(row.getPdfBytes()==null?null:row.getPdfBytes().clone())
            .kind(row.getKind()).refinementRevision(row.getRefinementRevision()).refinementUpdatedAt(row.getRefinementUpdatedAt())
            .refinementTemplate(row.getRefinementTemplate()).refinementFontFamily(row.getRefinementFontFamily()).refinementBodySize(row.getRefinementBodySize()).refinementHeading(row.getRefinementHeading()).build();
    }
    @BeforeEach void setup(){
        OwnerTestContext.bind(a);
        when(users.findById(a.getId())).thenReturn(Optional.of(a));when(users.findById(b.getId())).thenReturn(Optional.of(b));
        when(db.findOne(any(Query.class),eq(ResumePortfolioRecord.class))).thenAnswer(i->{
            Document q=i.<Query>getArgument(0).getQueryObject();
            return records.values().stream().filter(r->matches(r,q)).findFirst().map(ResumePortfolioServiceTest::copy).orElse(null);
        });
        when(db.find(any(Query.class),eq(ResumePortfolioRecord.class))).thenAnswer(i->{
            Query q=i.getArgument(0);
            if(!q.getFieldsObject().containsKey("refinementTemplate"))assertFalse(q.getFieldsObject().containsKey("resumeText"));
            return records.values().stream().filter(r->matches(r,q.getQueryObject())).map(ResumePortfolioServiceTest::copy).toList();
        });
        when(db.insert(any(ResumePortfolioRecord.class))).thenAnswer(i->{
            ResumePortfolioRecord row=i.getArgument(0);
            // MongoTemplate returns the inserted object, but persistence to BSON Date
            // loses sub-millisecond precision. Model that actual storage boundary.
            var stored=copy(row);
            stored.setUploadedAt(row.getUploadedAt().truncatedTo(ChronoUnit.MILLIS));
            if(records.putIfAbsent(row.getId(),stored)!=null)throw new DuplicateKeyException("fixture slot");
            return row;
        });
        when(db.findAndModify(any(Query.class),any(UpdateDefinition.class),any(FindAndModifyOptions.class),eq(ResumePortfolioRecord.class))).thenAnswer(i->{
            Document q=i.<Query>getArgument(0).getQueryObject(),update=i.<Update>getArgument(1).getUpdateObject();
            var row=records.values().stream().filter(r->matches(r,q)).findFirst().orElse(null);if(row==null)return null;
            Document set=update.get("$set",Document.class);row.setLabel(set.getString("label"));row.setResumeText(set.getString("resumeText"));
            row.setRefinementTemplate(set.getString("refinementTemplate"));row.setRefinementFontFamily(set.getString("refinementFontFamily"));row.setRefinementBodySize(set.getInteger("refinementBodySize"));row.setRefinementHeading(set.getString("refinementHeading"));
            row.setRefinementUpdatedAt((java.time.LocalDateTime)set.get("refinementUpdatedAt"));row.setRefinementRevision(row.getRefinementRevision()+1);
            return copy(row);
        });
        when(db.remove(any(Query.class),eq(ResumePortfolioRecord.class))).thenAnswer(i->{
            Document q=i.<Query>getArgument(0).getQueryObject();
            int old=records.size();records.entrySet().removeIf(e->matches(e.getValue(),q));
            return DeleteResult.acknowledged(old-records.size());
        });
    }
    @AfterEach void clear(){OwnerTestContext.clear();}
    static byte[] pdf(String text)throws Exception{
        try(var d=new PDDocument();var out=new ByteArrayOutputStream()){
            PDPage page=new PDPage();d.addPage(page);
            try(var c=new PDPageContentStream(d,page)){c.beginText();c.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA),12);
                c.newLineAtOffset(50,720);c.showText(text);c.endText();}
            d.save(out);return out.toByteArray();
        }
    }
    static MockMultipartFile upload(byte[] bytes){return new MockMultipartFile("file","private-original.pdf","application/pdf",bytes);}
    @Test void capActiveIdempotencyAndExplicitDeletion()throws Exception{
        byte[] bytes=pdf("Fictional Python Git resume");
        String first=operation();
        var one=service.create(a.getEmail(),upload(bytes.clone()),"Version one",first);
        assertEquals(first,one.recordId());assertTrue(one.textAvailable());assertEquals("private-original.pdf",one.fileName());
        assertEquals(one,service.create(a.getEmail(),upload(bytes.clone()),"Version one",first));
        assertEquals(1,records.size());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.create(a.getEmail(),upload(bytes.clone()),"Different label",first)).getStatusCode().value());
        String two=operation(),three=operation();
        service.create(a.getEmail(),upload(pdf("Version two distinct")),"Two",two);
        service.create(a.getEmail(),upload(pdf("Version three distinct")),"Three",three);
        assertEquals(3,service.list(a.getEmail()).size());
        byte[] fourth=pdf("Version four distinct");
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.create(a.getEmail(),upload(fourth.clone()),"Four",operation())).getStatusCode().value());
        service.delete(a.getEmail(),two);
        service.delete(a.getEmail(),two);
        assertEquals(2,service.list(a.getEmail()).size());
        service.create(a.getEmail(),upload(fourth.clone()),"Four",operation());assertEquals(3,records.size());
        assertArrayEquals(bytes,service.download(a.getEmail(),first));
        verify(db,atLeastOnce()).find(argThat(q->!q.getFieldsObject().containsKey("pdfBytes")&&!q.getFieldsObject().containsKey("resumeText")),eq(ResumePortfolioRecord.class));
        verifyNoInteractions(profiles); // no primary/profile/cache mutation
    }
    @Test void immediateSavedReviewHasIdenticalRevisionToCreateResponse()throws Exception{
        String id=operation();
        var metadata=service.create(a.getEmail(),upload(pdf("Fictional resume ready immediately")),"Practice",id);
        var reviewed=service.review(a.getEmail(),id,"");
        assertEquals("READY",reviewed.status());
        assertEquals(0,metadata.uploadedAt().getNano()%1_000_000);
        assertEquals(metadata.uploadedAt(),reviewed.uploadedAt());
        assertEquals(metadata.fileName(),reviewed.fileName());
        assertEquals(metadata,service.list(a.getEmail()).get(0));
        // A different record still has a different identity despite coincident milliseconds.
        var other=service.create(a.getEmail(),upload(pdf("Different fictional resume")),"Second",operation());
        assertNotEquals(metadata.recordId(),other.recordId());
    }
    @Test void exactOwnerAndReRegisteredAccountAreIsolated()throws Exception{
        byte[] bytes=pdf("Fictional Python project");String id=operation();
        service.create(a.getEmail(),upload(bytes.clone()),"Own version",id);
        OwnerTestContext.bind(b);
        assertTrue(service.list(b.getEmail()).isEmpty());
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.download(b.getEmail(),id)).getStatusCode().value());
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.review(b.getEmail(),id,"")).getStatusCode().value());
        service.delete(b.getEmail(),id);assertEquals(1,records.size());
        User successor=owner("new-owner",a.getEmail());
        when(users.findById(successor.getId())).thenReturn(Optional.of(successor));
        OwnerTestContext.bind(successor);
        assertTrue(service.list(a.getEmail()).isEmpty());
        assertThrows(ResponseStatusException.class,()->service.download(a.getEmail(),id));
        service.delete(a.getEmail(),id);assertEquals(1,records.size());
        OwnerTestContext.bind(a);when(users.findById(a.getId())).thenReturn(Optional.empty());
        assertEquals(401,assertThrows(ResponseStatusException.class,()->service.delete(a.getEmail(),id)).getStatusCode().value());
        assertEquals(1,records.size());
    }
    @Test void editableExactVersionRejectsForeignAccountAndRevision()throws Exception{
        byte[] bytes=pdf("Exact fictional archive source");String id=operation();var metadata=service.create(a.getEmail(),upload(bytes.clone()),"Fixture",id);
        clearInvocations(db,profiles,users,resumes);
        assertTrue(service.editable(a.getEmail(),id,metadata.uploadedAt().toString()).text().contains("Exact fictional archive source"));
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.editable(a.getEmail(),id,"2020-01-01T00:00:00")).getStatusCode().value());
        OwnerTestContext.bind(b);assertEquals(404,assertThrows(ResponseStatusException.class,()->service.editable(b.getEmail(),id,metadata.uploadedAt().toString())).getStatusCode().value());
        verifyNoInteractions(profiles,resumes);verify(db,never()).insert(any(ResumePortfolioRecord.class));
        assertArrayEquals(bytes,records.values().iterator().next().getPdfBytes());
    }
    @Test void actualRecomputedReviewAndInvalidUpload()throws Exception{
        byte[] bytes=pdf("Fictional Python Git SQL");
        String id=operation();
        service.create(a.getEmail(),upload(bytes.clone()),"Practice",id);
        when(profiles.findByEmailAndOwnerAccountId(a.getEmail(),a.getId())).thenReturn(Optional.of(StudentProfile.builder()
            .email(a.getEmail()).ownerAccountId(a.getId()).dreamRole("AI/ML Engineer").currentYear("3rd Year").skills(List.of("Python","Git")).build()));
        var reviewed=service.review(a.getEmail(),id,null);
        assertEquals("READY",reviewed.status());assertEquals("AI/ML Engineer",reviewed.targetRole());
        assertEquals("3rd Year",reviewed.academicStage());assertEquals("private-original.pdf",reviewed.fileName());assertTrue(reviewed.roleMentions().contains("Python"));
        assertEquals("",service.review(a.getEmail(),id,"").targetRole());
        assertEquals(400,assertThrows(ResponseStatusException.class,()->service.create(a.getEmail(),upload("not a PDF".getBytes()),"Bad",operation())).getStatusCode().value());
        assertEquals(400,assertThrows(ResponseStatusException.class,()->service.create(a.getEmail(),upload(bytes.clone()),"x".repeat(81),operation())).getStatusCode().value());
        assertEquals(400,assertThrows(ResponseStatusException.class,()->service.create(a.getEmail(),upload(bytes.clone()),"Bad","not-id")).getStatusCode().value());
        assertEquals(1,records.size());
    }
    @Test void exactBytesDeduplicateExtraAndRejectCurrentPrimaryWithoutMutation()throws Exception{
        String first=operation();byte[] bytes=pdf("Fictional distinct file");
        var original=service.create(a.getEmail(),new MockMultipartFile("file","C:\\fakepath\\Review.pdf","application/pdf",bytes.clone()),"",first);
        var same=service.create(a.getEmail(),new MockMultipartFile("file","Other.pdf","application/pdf",bytes.clone()),"New label",operation());
        assertEquals(original,same);assertEquals("Review.pdf",same.fileName());assertEquals("Review",same.label());assertEquals(1,records.size());
        byte[] primaryBytes=pdf("Primary only");
        when(resumes.findByEmailAndOwnerAccountId(a.getEmail(),a.getId())).thenReturn(Optional.of(Resume.builder().email(a.getEmail()).ownerAccountId(a.getId()).pdfBytes(primaryBytes).build()));
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.create(a.getEmail(),upload(primaryBytes.clone()),"Duplicate",operation())).getStatusCode().value());
        assertEquals(1,records.size());
        OwnerTestContext.bind(b);
        // Identical content remains private to each account; no cross-owner dedup.
        assertNotEquals(first,service.create(b.getEmail(),upload(bytes.clone()),"Separate",operation()).recordId());
        assertEquals(2,records.size());
    }
    static RefinedResumeData.SaveRequest refined(String op,Long revision,String label,String text,String template){
        return new RefinedResumeData.SaveRequest(op,revision,label,text,template,"SERIF",12,"ACCENT",true);
    }
    @Test void refinedVersionIsCanonicalEditableOnlyAndNeverMasqueradesAsPdf(){
        String id=operation(),text="Fictional learner\nProjects\nBuilt a Python tool";
        var request=refined(id,null,"Internship version",text,"REFERENCE");
        var first=service.createRefined(a.getEmail(),request);
        assertTrue(first.refined());assertNull(first.fileName());assertNull(first.pageCount());assertEquals(1L,first.refinementRevision());
        assertEquals(first,service.createRefined(a.getEmail(),request));
        assertEquals(first,service.createRefined(a.getEmail(),refined(operation(),null,"Different name",text,"REFERENCE")));
        assertEquals(1,records.size());assertEquals(first,service.list(a.getEmail()).get(0));
        var view=service.getRefined(a.getEmail(),id);assertEquals(first,view.metadata());assertEquals(text,view.content().text());
        assertEquals("REFERENCE",view.content().template());assertEquals("SERIF",view.content().fontFamily());assertEquals(12,view.content().bodySize());
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.review(a.getEmail(),id,"")).getStatusCode().value());
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.download(a.getEmail(),id)).getStatusCode().value());
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.editable(a.getEmail(),id,first.uploadedAt().toString())).getStatusCode().value());
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.neutralAiReview(a.getEmail(),id,first.uploadedAt())).getStatusCode().value());
        service.delete(a.getEmail(),id);assertEquals(1,records.size()); // no legacy bypass of revision-confirmed editable deletion
        service.deleteRefined(a.getEmail(),id,1L);assertTrue(records.isEmpty());
        verifyNoInteractions(resumes,profiles);
    }
    @Test void updateRefinedCasDedupAndSharedPortfolioCapPreserveOriginal()throws Exception{
        byte[] original=pdf("Fictional PDF original");
        var uploaded=service.create(a.getEmail(),upload(original.clone()),"Uploaded",operation());
        String id=operation();
        var one=service.createRefined(a.getEmail(),refined(id,null,"First","Fictional text A","MODERN"));
        var edited=refined(null,1L,"Updated","Fictional text B","ORIGINAL");
        var two=service.updateRefined(a.getEmail(),id,edited);
        assertEquals(one.recordId(),two.recordId());assertEquals(2L,two.refinementRevision());assertEquals(one.uploadedAt(),two.uploadedAt());
        assertEquals(two,service.updateRefined(a.getEmail(),id,edited)); // lost response retry
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.updateRefined(a.getEmail(),id,refined(null,1L,"Old","Fictional stale edit","MINIMAL"))).getStatusCode().value());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.deleteRefined(a.getEmail(),id,1L)).getStatusCode().value());
        var other=service.createRefined(a.getEmail(),refined(operation(),null,"Other","Fictional text C","MODERN"));
        assertEquals(3,records.size());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.createRefined(a.getEmail(),refined(operation(),null,"Overflow","Fictional text D","MODERN"))).getStatusCode().value());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.updateRefined(a.getEmail(),id,refined(null,2L,"Duplicate","Fictional text C","MODERN"))).getStatusCode().value());
        assertEquals("Fictional text B",service.getRefined(a.getEmail(),id).content().text());
        assertArrayEquals(original,service.download(a.getEmail(),uploaded.recordId()));assertFalse(uploaded.refined());
        service.deleteRefined(a.getEmail(),other.recordId(),1L);assertEquals(2,records.size());
    }
    @Test void refinedForeignStaleOwnerAndInvalidApprovalFailClosed(){
        String id=operation();service.createRefined(a.getEmail(),refined(id,null,"Version","Fictional own draft","MODERN"));
        OwnerTestContext.bind(b);
        assertTrue(service.list(b.getEmail()).isEmpty());
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.getRefined(b.getEmail(),id)).getStatusCode().value());
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.updateRefined(b.getEmail(),id,refined(null,1L,"Foreign","Fictional text","MODERN"))).getStatusCode().value());
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.deleteRefined(b.getEmail(),id,1L)).getStatusCode().value());
        OwnerTestContext.bind(a);
        var invalid=new RefinedResumeData.SaveRequest(operation(),null,"Label","Fictional text","MODERN","SANS",11,"LINE",false);
        assertEquals(400,assertThrows(ResponseStatusException.class,()->service.createRefined(a.getEmail(),invalid)).getStatusCode().value());
        assertEquals(400,assertThrows(ResponseStatusException.class,()->service.createRefined(a.getEmail(),refined(operation(),null,"Label","[Add real result]","MODERN"))).getStatusCode().value());
        assertEquals(400,assertThrows(ResponseStatusException.class,()->service.createRefined(a.getEmail(),refined(operation(),null,"Label","x".repeat(12001),"MODERN"))).getStatusCode().value());
        when(users.findById(a.getId())).thenReturn(Optional.empty());
        assertEquals(401,assertThrows(ResponseStatusException.class,()->service.updateRefined(a.getEmail(),id,refined(null,1L,"Version","Fictional changed","MODERN"))).getStatusCode().value());
        assertEquals(1,records.size());
    }
    @Test void concurrentSameOperationCreatesOnlyOneRecord()throws Exception{
        String id=operation();byte[] bytes=pdf("Fictional resume");
        ExecutorService executor=Executors.newFixedThreadPool(2);
        try{
            Callable<ResumePortfolioService.Metadata> create=()->{OwnerTestContext.bind(a);try{return service.create(a.getEmail(),upload(bytes.clone()),"Same",id);}finally{OwnerTestContext.clear();}};
            Future<ResumePortfolioService.Metadata> first=executor.submit(create),second=executor.submit(create);
            assertEquals(first.get(10,TimeUnit.SECONDS),second.get(10,TimeUnit.SECONDS));assertEquals(1,records.size());
        }finally{executor.shutdownNow();}
    }
}

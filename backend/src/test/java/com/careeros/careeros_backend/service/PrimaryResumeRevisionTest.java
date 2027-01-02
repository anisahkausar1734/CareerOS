package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Resume;
import com.careeros.careeros_backend.repository.ResumeRepository;
import com.mongodb.client.result.DeleteResult;
import org.junit.jupiter.api.*;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class PrimaryResumeRevisionTest {
    final ResumeRepository repository=mock(ResumeRepository.class);
    final ResumePrivacyLifecycle privacy=mock(ResumePrivacyLifecycle.class);
    final MongoTemplate mongo=mock(MongoTemplate.class);
    final ResumeService service=new ResumeService(repository,privacy,mongo);
    final String email="learner@example.test",owner="owner-a";
    final LocalDateTime revision=LocalDateTime.parse("2027-01-02T12:00:00.123");
    final byte[] original={1,2,3};
    @BeforeEach void setup(){
        OwnerTestContext.bind(ResumePortfolioServiceTest.owner(owner,email));
        when(repository.findByEmailAndOwnerAccountId(email,owner)).thenReturn(Optional.of(Resume.builder().id("record-a").email(email).ownerAccountId(owner).pdfBytes(original).resumeFileName("original.pdf").uploadedAt(revision).build()));
    }
    @AfterEach void clear(){OwnerTestContext.clear();}
    @Test void staleDeleteAndReplaceFailBeforeCleanup() throws Exception {
        String stale="2027-01-02T12:00:00.122";
        var file=new MockMultipartFile("file","replacement.pdf","application/pdf",ResumePortfolioServiceTest.pdf("Synthetic example"));
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.deleteResume(email,stale)).getStatusCode().value());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.uploadResume(email,file,false,stale)).getStatusCode().value());
        verifyNoInteractions(privacy,mongo);
    }
    @Test void exactDeleteUsesOwnerRowTimestampAndBytes() {
        when(mongo.remove(any(Query.class),eq(Resume.class))).thenAnswer(i->{
            var q=i.<Query>getArgument(0).getQueryObject();assertEquals(owner,q.get("ownerAccountId"));assertEquals(email,q.get("email"));assertEquals("record-a",q.get("_id"));assertEquals(revision,q.get("uploadedAt"));assertArrayEquals(original,(byte[])q.get("pdfBytes"));return DeleteResult.acknowledged(1);
        });
        service.deleteResume(email,revision.toString());
        verify(privacy).clearRetiredArtifacts(email);verify(privacy).syncProfileFlags(email,false);
    }
    @Test void exactReplaceUsesSameCasAndAdvanceRevision() throws Exception {
        var bytes=ResumePortfolioServiceTest.pdf("Synthetic replacement");
        var file=new MockMultipartFile("file","replacement.pdf","application/pdf",bytes);
        when(mongo.find(any(Query.class),eq(com.careeros.careeros_backend.model.ResumePortfolioRecord.class))).thenReturn(List.of());
        when(mongo.findAndModify(any(Query.class),any(UpdateDefinition.class),any(FindAndModifyOptions.class),eq(Resume.class))).thenAnswer(i->{
            var q=i.<Query>getArgument(0).getQueryObject();assertEquals(owner,q.get("ownerAccountId"));assertEquals(revision,q.get("uploadedAt"));assertArrayEquals(original,(byte[])q.get("pdfBytes"));
            var changes=i.<UpdateDefinition>getArgument(1).getUpdateObject().get("$set",org.bson.Document.class);
            assertArrayEquals(bytes,(byte[])changes.get("pdfBytes"));LocalDateTime next=(LocalDateTime)changes.get("uploadedAt");assertTrue(next.isAfter(revision));assertEquals(0,next.getNano()%1_000_000);
            return Resume.builder().email(email).ownerAccountId(owner).pdfBytes(bytes).resumeFileName("replacement.pdf").uploadedAt(next).build();
        });
        assertEquals("replacement.pdf",service.uploadResume(email,file,false,revision.toString()).getResumeFileName());
        verify(privacy).syncProfileFlags(email,true);
    }
}

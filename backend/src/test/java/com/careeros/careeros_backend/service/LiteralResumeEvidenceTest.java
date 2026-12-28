package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Resume;
import com.careeros.careeros_backend.repository.StudentProfileRepository;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.*;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockMultipartFile;
import java.io.ByteArrayOutputStream;
import java.util.*;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LiteralResumeEvidenceTest {
    static byte[] pdf(String[]... pages)throws Exception{
        try(var doc=new PDDocument();var out=new ByteArrayOutputStream()){
            for(String[] lines:pages){
                var page=new PDPage();doc.addPage(page);
                if(lines.length==0)continue;
                try(var content=new PDPageContentStream(doc,page)){
                    content.beginText();content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA),12);
                    content.newLineAtOffset(50,720);
                    for(String line:lines){content.showText(line);content.newLineAtOffset(0,-18);}
                    content.endText();
                }
            }
            doc.save(out);return out.toByteArray();
        }
    }
    static Resume extract(byte[] bytes){
        var parsed=ResumePdfExtractor.parse(new MockMultipartFile("file","fictional.pdf","application/pdf",bytes),false);
        return Resume.builder().pdfBytes(parsed.bytes()).resumeText(parsed.text()).pageCount(parsed.pageCount())
            .pagesWithUsableText(parsed.pagesWithUsableText()).build();
    }
    static Map<String,String> labels(LocalResumeReviewService.CatalogEvidence evidence){
        return evidence.terms().stream().collect(Collectors.toMap(LocalResumeReviewService.CatalogTerm::label,LocalResumeReviewService.CatalogTerm::status));
    }
    @Test void actualPdfLiteralEvidenceIsIndependentOfRoleAndProfile()throws Exception{
        Resume resume=extract(pdf(new String[]{"Fictional student","Technical Skills","JavaScript, MySQL, AWS, GitHub, C++, C#, AutoCAD, Node.js",
            "Python, React, REST API, Flutter, Terraform","ML, pytest","java@example.test","https://example.test/SQL/Git",
            "No prior experience in Data pipelines","https://github.com/fictional/Azure"}));
        var general=LocalResumeReviewService.reviewDocument(resume,null,"","Unknown");
        assertEquals("READY",general.status());assertNull(general.roleCoverage());
        var evidence=general.catalogEvidence();
        assertEquals("literal-skills-v1",evidence.version());assertEquals("COMPLETE",evidence.coverage());
        assertTrue(evidence.terms().size()<=LiteralResumeEvidence.MAX_TERMS);assertTrue(evidence.terms().size()>120);
        var terms=labels(evidence);
        for(String label:List.of("JavaScript","MySQL","AWS","GitHub","C++","C#","AutoCAD","Node.js","Python","React","REST API","Flutter","Terraform","pytest","Data pipelines"))
            assertEquals("OBSERVED",terms.get(label),label);
        for(String label:List.of("Java","SQL","Azure","Git","CAD","REST APIs","Machine Learning","PostgreSQL"))assertEquals("NOT_DETECTED",terms.get(label),label);
        for(String unsupported:List.of("C","R","Go","Backend framework","Programming language (Java/Python/C++/C#/Go/JavaScript)"))assertFalse(terms.containsKey(unsupported));
        var focused=LocalResumeReviewService.reviewDocument(resume,null,"Backend Engineer","3rd Year");
        assertEquals(evidence,focused.catalogEvidence()); // no target-role reduction or inferred alias
        String rendered=evidence.toString();
        assertFalse(rendered.contains("java@example.test"));assertFalse(rendered.contains("Fictional student"));assertFalse(rendered.contains("example.test"));
    }
    @Test void partialLegacyAndUnavailableNeverTurnUnseenWordsIntoLoss()throws Exception{
        Resume partial=extract(pdf(new String[]{"Python"},new String[0]));
        var result=LocalResumeReviewService.reviewDocument(partial,null,"","Unknown").catalogEvidence();
        assertEquals("PARTIAL",result.coverage());assertEquals("OBSERVED",labels(result).get("Python"));
        assertEquals("NOT_ASSESSED",labels(result).get("SQL"));
        partial.setPageCount(null);partial.setPagesWithUsableText(null);
        result=LocalResumeReviewService.reviewDocument(partial,null,"","Unknown").catalogEvidence();
        assertEquals("UNKNOWN",result.coverage());assertEquals("OBSERVED",labels(result).get("Python"));assertEquals("NOT_ASSESSED",labels(result).get("SQL"));
        Resume unreadable=extract(pdf(new String[0]));
        var unavailable=LocalResumeReviewService.reviewDocument(unreadable,null,"","Unknown");
        assertEquals("TEXT_UNAVAILABLE",unavailable.status());assertEquals("UNAVAILABLE",unavailable.catalogEvidence().coverage());
        assertTrue(unavailable.catalogEvidence().terms().stream().allMatch(t->t.status().equals("NOT_ASSESSED")));
        var absent=LocalResumeReviewService.reviewDocument(null,null,"","Unknown");
        assertEquals("RESUME_REQUIRED",absent.status());assertEquals("UNAVAILABLE",absent.catalogEvidence().coverage());
        assertTrue(absent.catalogEvidence().terms().stream().allMatch(t->t.status().equals("NOT_ASSESSED")));
    }
    @Test void actualTemporaryPreviewHasCatalogWithoutReadingStoredProfile()throws Exception{
        StudentProfileRepository profiles=mock(StudentProfileRepository.class);
        ResumePreviewService preview=new ResumePreviewService(profiles);
        var owner=com.careeros.careeros_backend.model.User.builder().id("fictional-owner").email("fixture@example.test").isActive(true).ownershipSchema(1).authVersion(0L).build();
        OwnerTestContext.bind(owner);
        try{
            byte[] bytes=pdf(new String[]{"Electrical Circuits and Arduino","Lab safety"});
            var reviewed=preview.preview(owner.getEmail(),new MockMultipartFile("file","private-fixture.pdf","application/pdf",bytes),"","Unknown","false").review();
            assertEquals("COMPLETE",reviewed.catalogEvidence().coverage());assertEquals("OBSERVED",labels(reviewed.catalogEvidence()).get("Electrical Circuits"));
            assertEquals("OBSERVED",labels(reviewed.catalogEvidence()).get("Arduino"));assertEquals("NOT_DETECTED",labels(reviewed.catalogEvidence()).get("Python"));
            assertNull(reviewed.fileName());assertTrue(reviewed.profileMentions().isEmpty());verifyNoInteractions(profiles);
        }finally{OwnerTestContext.clear();}
    }
}

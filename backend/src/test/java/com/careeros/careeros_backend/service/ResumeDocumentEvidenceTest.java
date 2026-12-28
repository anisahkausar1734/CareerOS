package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Resume;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ResumeDocumentEvidenceTest {
    private static Resume fixture(String text){return Resume.builder().pdfBytes(new byte[]{1}).resumeText(text).pageCount(2).pagesWithUsableText(1).build();}
    private static String status(LocalResumeReviewService.DocumentEvidence report,String id){
        return report.checks().stream().filter(check->check.id().equals(id)).findFirst().orElseThrow().status();
    }
    @Test void privateTextProducesOnlyAggregateEvidenceAndOptionalSections(){
        String source="""
            Fictional private name
            fake.private@example.test
            +91 9876543210
            https://github.com/fake-owner/private-fixture
            Education
            Expected graduation 2028
            Skills
            Projects
            Experience
            Certifications
            Achievements
            Built a fictional sample with 4 tests
            Built a fictional sample with 4 tests
            Implemented a small synthetic workflow
            """;
        var report=ResumeDocumentEvidence.inspect(fixture(source));
        assertTrue(report.hasPdf());assertEquals(2,report.pageCount());assertEquals(1,report.pagesWithUsableText());
        assertEquals(source.length(),report.extractedCharacters());assertEquals(14,report.nonblankLines());
        assertEquals(3,report.actionLineCount());assertEquals(2,report.possibleResultLineCount());assertEquals(1,report.repeatedLineCount());
        for(String id:java.util.List.of("usable_text","email","phone","link","education","graduation","skills","projects","experience","certifications","achievements","action_wording","result_wording","repeated_lines"))
            assertEquals("OBSERVED",status(report,id),id);
        assertEquals("NOT_ASSESSED",status(report,"layout"));assertEquals("NOT_ASSESSED",status(report,"ats"));
        for(String literal:java.util.List.of("fake.private","9876543210","private-fixture","Fictional private name","fictional sample","2028"))
            assertFalse(report.toString().contains(literal),literal);
    }
    @Test void headingAndStandaloneVerbDoNotMakeAchievementOrResultProof(){
        var full=fixture("Skills\nExperience\nBuilt\nDeveloped -\n2024 - 2028\nJavaScript\n");full.setPagesWithUsableText(2);
        var report=ResumeDocumentEvidence.inspect(full);
        assertEquals("OBSERVED",status(report,"skills"));assertEquals("OBSERVED",status(report,"experience"));
        assertEquals("NOT_DETECTED",status(report,"phone"));assertEquals("NOT_DETECTED",status(report,"graduation"));
        assertEquals("NOT_DETECTED",status(report,"achievements"));assertEquals(0,report.actionLineCount());assertEquals(0,report.possibleResultLineCount());
    }
    @Test void missingLegacyAndUnreadableEvidenceAreDistinct(){
        var absent=ResumeDocumentEvidence.inspect(null);
        assertFalse(absent.hasPdf());assertNull(absent.extractedCharacters());assertEquals("NOT_ASSESSED",status(absent,"email"));
        var legacy=fixture("Java");legacy.setPageCount(null);legacy.setPagesWithUsableText(null);
        var known=ResumeDocumentEvidence.inspect(legacy);
        assertTrue(known.hasPdf());assertEquals(4,known.extractedCharacters());assertNull(known.pageCount());assertNull(known.pagesWithUsableText());
        var scanned=fixture("\n");scanned.setPagesWithUsableText(0);
        var unreadable=ResumeDocumentEvidence.inspect(scanned);
        assertTrue(unreadable.hasPdf());assertEquals(2,unreadable.pageCount());assertEquals(0,unreadable.pagesWithUsableText());assertNull(unreadable.actionLineCount());
        assertEquals("NOT_DETECTED",status(unreadable,"usable_text"));assertEquals("NOT_ASSESSED",status(unreadable,"email"));
        var oversize=ResumeDocumentEvidence.inspect(fixture("A".repeat(ResumeService.MAX_EXTRACTED_CHARS+1)));
        assertNull(oversize.extractedCharacters());assertEquals("NOT_ASSESSED",status(oversize,"usable_text"));
    }
}

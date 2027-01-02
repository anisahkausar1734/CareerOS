package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Resume;
import com.careeros.careeros_backend.model.StudentProfile;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ResumeProjectSectionEvidenceTest {
    static LocalResumeReviewService.Review review(String[]... pages)throws Exception{
        var parsed=LiteralResumeEvidenceTest.extract(LiteralResumeEvidenceTest.pdf(pages));
        return LocalResumeReviewService.reviewDocument(parsed,StudentProfile.builder().skills(List.of("Docker","Java")).build(),"Backend Engineer","3rd Year",true);
    }
    @Test void reviewsActualPdfProjectBlockNotOtherSectionsOrProfile()throws Exception{
        var result=review(new String[]{"Fictional Student","Education","Java course","Technical Skills","MongoDB, Docker",
            "PROJECTS","Project 1: Private title AWS","Developed Python data workflow","Tested 12 requests","https://example.test/Git/Testing","Project 2: Private title Azure",
            "Implemented React interface","Used HTML and CSS","Experience","Developed Spring Boot application",
            "Tested 99 endpoints","References","Kubernetes"}).projectEvidence();
        assertEquals("REVIEWABLE",result.status());assertEquals("COMPLETE",result.textCoverage());assertEquals("NEXT_RECOGNIZED_HEADING",result.boundary());
        assertEquals("EXPLICIT_LABELS",result.entryMode());assertEquals(2,result.entries().size());
        assertEquals(Set.of("Python","React","HTML","CSS"),new HashSet<>(result.summary().terms()));
        assertEquals(Set.of("Python","React"),new HashSet<>(result.summary().actionTerms()));
        assertEquals(3,result.summary().actionLines());assertEquals(1,result.summary().testingLines());assertEquals(1,result.summary().numericResultLines());
        var first=result.entries().get(0);var second=result.entries().get(1);
        assertEquals(List.of("Python"),first.terms());assertEquals(1,first.numericResultLines());
        assertEquals(Set.of("React","HTML","CSS"),new HashSet<>(second.terms()));assertEquals(0,second.numericResultLines());
        assertFalse(result.summary().terms().contains("Java"));assertFalse(result.summary().terms().contains("Docker"));
        String json=new tools.jackson.databind.ObjectMapper().writeValueAsString(result);
        assertTrue(json.contains("project-section-cues-v1"));assertTrue(json.contains("Python"));
        for(String secret:List.of("Private title","Fictional Student","example.test","Developed Python data workflow","Spring Boot","AWS","Azure","Git","Testing"))assertFalse(json.contains(secret),secret);
    }
    @Test void ordinaryProjectTitlesRemainSectionWideAndNoInferredEntries()throws Exception{
        var result=review(new String[]{"Projects","Study Planner","Built Python task list","Library App","Implemented SQL database","Soft Skills: Docker"}).projectEvidence();
        assertEquals("REVIEWABLE",result.status());assertEquals("UNCONFIRMED",result.entryMode());assertTrue(result.entries().isEmpty());
        assertEquals(Set.of("Python","SQL"),new HashSet<>(result.summary().terms()));assertEquals(2,result.summary().actionLines());
        assertEquals("NEXT_RECOGNIZED_HEADING",result.boundary());
    }
    @Test void missingAmbiguousEmptyIncompleteAndBoundsAreHonest()throws Exception{
        assertEquals("NOT_DETECTED",review(new String[]{"Education","Studied Python","Experience","Developed Java projects"}).projectEvidence().status());
        assertEquals("AMBIGUOUS",review(new String[]{"Projects","Built Python tool","Education","Projects","Implemented React"}).projectEvidence().status());
        assertEquals("EMPTY",review(new String[]{"Projects","Education","University"}).projectEvidence().status());
        assertEquals("EMPTY",review(new String[]{"Projects","Project 1: Title"}).projectEvidence().status());
        var partial=review(new String[]{"Projects","Project 1: Name","Built Python tool"},new String[0]).projectEvidence();
        assertEquals("REVIEWABLE",partial.status());assertEquals("PARTIAL",partial.textCoverage());assertTrue(partial.entries().isEmpty());
        assertEquals("AMBIGUOUS",review(new String[]{"Python"},new String[0]).projectEvidence().status());
        assertEquals("UNAVAILABLE",review(new String[0]).projectEvidence().status());
        var oversized=Resume.builder().pdfBytes(new byte[]{1}).resumeText("Projects\n"+"Built Java demo\n".repeat(121)).pageCount(1).pagesWithUsableText(1).build();
        assertEquals("LIMITED",LocalResumeReviewService.reviewDocument(oversized,null,"","Unknown").projectEvidence().status());
    }
    @Test void lineAssociationAndContactMaskingDoNotCreateFalseActionLabels()throws Exception{
        var result=review(new String[]{"Projects","Created machine","learning materials","Built app HTTPS://example.test/Python/Testing","python@example.test","No testing was conducted","Skills","React"}).projectEvidence();
        assertFalse(result.summary().terms().contains("Machine Learning"));assertFalse(result.summary().terms().contains("Python"));
        assertEquals(2,result.summary().actionLines());assertEquals(1,result.summary().testingLines()); // wording, explicitly not proof
        assertTrue(result.summary().actionTerms().isEmpty());assertEquals(0,result.summary().numericResultLines());
    }
}

package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.Resume;
import com.careeros.careeros_backend.model.StudentProfile;
import java.io.ByteArrayOutputStream;
import java.util.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import static org.junit.jupiter.api.Assertions.*;

/** Real synthetic PDFs through the exact bounded upload/preview extractor;
 * no account lookup, external call, persistence or human outcome prediction. */
class ResumeContextReviewTest {
    private static Resume pdf(String[]... pages)throws Exception{
        byte[] bytes;
        try(var doc=new PDDocument();var output=new ByteArrayOutputStream()){
            for(String[] lines:pages){
                var page=new PDPage();doc.addPage(page);
                if(lines.length==0)continue;
                try(var stream=new PDPageContentStream(doc,page)){
                    stream.beginText();stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA),11);
                    stream.newLineAtOffset(45,745);
                    for(String line:lines){stream.showText(line);stream.newLineAtOffset(0,-17);}
                    stream.endText();
                }
            }
            doc.save(output);bytes=output.toByteArray();
        }
        var parsed=ResumePdfExtractor.parse(new MockMultipartFile("file","fixture.pdf","application/pdf",bytes),false);
        return Resume.builder().pdfBytes(parsed.bytes()).resumeText(parsed.text()).pageCount(parsed.pageCount()).pagesWithUsableText(parsed.pagesWithUsableText()).build();
    }
    private static String status(LocalResumeReviewService.Review r,String id){
        return r.documentEvidence().checks().stream().filter(c->c.id().equals(id)).findFirst().orElseThrow().status();
    }
    private static void observed(LocalResumeReviewService.Review r,String... ids){
        for(String id:ids)assertEquals("OBSERVED",status(r,id),id);
    }
    @Test void beginnerWithCourseworkAndServiceNeedsNoInternshipOrProjectHeading()throws Exception{
        var document=pdf(new String[]{"Fictional Beginner","first@example.test","EDUCATION","Example Institute of Technology",
            "B.Tech Mechanical Engineering | 2026 - 2030","Relevant Coursework: engineering graphics, calculus","SKILLS",
            "Technical drawing, spreadsheet use","VOLUNTEER EXPERIENCE","Assisted 4 students during a workshop"});
        var r=LocalResumeReviewService.reviewDocument(document,null,"","1st Year");
        assertEquals("READY",r.status());assertEquals("1st Year",r.academicStage());assertNull(r.roleCoverage());assertNull(r.profileCoverage());
        observed(r,"education","degree","institution","education_dates","coursework","skills","volunteering","action_wording","result_wording");
        assertEquals("NOT_DETECTED",status(r,"projects"));assertEquals("NOT_DETECTED",status(r,"internships"));assertEquals("NOT_DETECTED",status(r,"publications"));
        assertTrue(r.gaps().isEmpty());assertTrue(r.checklist().stream().anyMatch(c->c.title().equals("Project or experience heading")&&c.found()));
        assertTrue(r.nextMilestone().contains("beginner"));assertTrue(r.summary().contains("not a quality grade"));
        assertFalse(r.toString().contains("first@example.test"));assertFalse(r.toString().contains("2030"));assertFalse(r.toString().contains("Fictional Beginner"));
    }
    @Test void researchCvRecognizesAcademicLabThesisPublicationAndPresentationCuesWithoutVerifyingClaims()throws Exception{
        var document=pdf(new String[]{"Fictional Researcher","research@example.test","ACADEMIC QUALIFICATIONS",
            "Example University | Bachelor of Science | 2025 - 2029","CGPA: 8.4/10","LABORATORY SKILLS","Microscopy, data tables",
            "RESEARCH EXPERIENCE","Conducted 6 experiments with synthetic samples","LABORATORY WORK","Calibrated apparatus and reported observations",
            "THESIS","Prepared a study of fictional measurements","PUBLICATIONS","Manuscript under review","POSTER PRESENTATIONS",
            "Presented a classroom poster","REFERENCES","Available on request"});
        var r=LocalResumeReviewService.reviewDocument(document,null,"","Unknown");
        observed(r,"education","degree","institution","education_dates","academic_results","skills","research","lab","thesis","publications","presentations","references","action_wording","result_wording");
        assertNull(r.roleCoverage());assertTrue(r.gaps().isEmpty());assertEquals(4,r.documentEvidence().actionLineCount());assertEquals(1,r.documentEvidence().possibleResultLineCount());
        assertTrue(r.documentEvidence().checks().stream().filter(c->c.id().equals("publications")).findFirst().orElseThrow().evidence().contains("not verified"));
        assertFalse(r.toString().contains("8.4"));assertFalse(r.toString().contains("Manuscript under review"));assertFalse(r.toString().contains("research@example.test"));
    }
    @Test void finalYearWorkAndLeadershipAreEvidencePathsAndAmbiguousSkillsAreNeutral()throws Exception{
        var document=pdf(new String[]{"Fictional Senior","senior@example.test","EDUCATION","Example College | B.E. Civil Engineering | Expected graduation 2027",
            "SKILLS","AutoCAD, surveying","EMPLOYMENT HISTORY","PART-TIME JOBS","Maintained equipment and served customers",
            "INDUSTRIAL TRAINING","Prepared 3 reports","LEADERSHIP & SERVICE","Coordinated 2 events",
            "LANGUAGE SKILLS","English","DESIGN PORTFOLIO","AWARDS","Fictional recognition"});
        var profile=StudentProfile.builder().skills(List.of("AutoCAD","C","R")).build();
        var r=LocalResumeReviewService.reviewDocument(document,profile,"","4th Year");
        observed(r,"degree","institution","graduation","experience","part_time_work","internships","leadership","languages","portfolio","achievements");
        assertTrue(r.gaps().isEmpty());assertEquals(List.of("AutoCAD"),r.profileMentions());assertTrue(r.profileNotFound().isEmpty());assertEquals(100,r.profileCoverage());
        assertTrue(r.narrative().contains("Ambiguous one-character"));assertTrue(r.nextMilestone().contains("Tailor relevant actual experiences"));
        assertNull(r.roleCoverage());
    }
    @Test void absentCuesOnPartialPagesAreUnassessedAndBodyWordsDoNotCreateSections()throws Exception{
        var partial=LocalResumeReviewService.reviewDocument(pdf(new String[]{"EDUCATION","Example Institute | B.Tech"},new String[0]),null,"","Unknown");
        assertEquals(2,partial.documentEvidence().pageCount());assertEquals(1,partial.documentEvidence().pagesWithUsableText());
        observed(partial,"education","degree","institution");
        for(String id:List.of("email","skills","projects","internships","research","publications"))assertEquals("NOT_ASSESSED",status(partial,id),id);
        assertTrue(partial.gaps().isEmpty());assertTrue(partial.nextMilestone().contains("pages"));assertTrue(partial.narrative().contains("Unseen content was not assessed"));
        var complete=LocalResumeReviewService.reviewDocument(pdf(new String[]{"ADDITIONAL INFORMATION","Improved college event response in 5 ms",
            "Prepared a project about publication formats","Design Projects","Reviewed a document on research methods"}),null,"","Unknown");
        for(String id:List.of("coursework","research","publications","degree","institution"))assertEquals("NOT_DETECTED",status(complete,id),id);
        observed(complete,"projects");
        // A recognized heading must not count as an action-word bullet.
        assertEquals(3,complete.documentEvidence().actionLineCount());
    }
}

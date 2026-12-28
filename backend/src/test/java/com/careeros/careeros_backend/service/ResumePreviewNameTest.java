package com.careeros.careeros_backend.service;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static com.careeros.careeros_backend.service.ResumePreviewService.NameCue.*;
class ResumePreviewNameTest {
    @Test void exactFirstHeaderNameIsOnlyTentativelyMatched(){
        assertEquals(LIKELY_MATCH,ResumePreviewService.compareName("Mira Sen",List.of("MIRA  SEN")));
        assertEquals(LIKELY_MATCH,ResumePreviewService.compareName("Éva O’Neil",List.of("Resume","éva O'NEIL")));
        assertEquals(LIKELY_MATCH,ResumePreviewService.compareName("Mira Anne-Marie",List.of("MIRA ANNE‑MARIE")));
        assertEquals(NO_MATCH,ResumePreviewService.compareName("Mira Sen",List.of("Jordan Wells","Mira Sen")));
        assertEquals(UNCERTAIN,ResumePreviewService.compareName("Mira Sen",List.of("Education","Mira Sen")));
        assertEquals(UNCERTAIN,ResumePreviewService.compareName("Mira Sen",List.of("M. Sen")));
        assertEquals(UNCERTAIN,ResumePreviewService.compareName("Mira",List.of("Mira")));
        assertEquals(UNCERTAIN,ResumePreviewService.compareName("Mira Sen",List.of("Mira Sen | email@example.test")));
        assertEquals(UNCERTAIN,ResumePreviewService.compareName("Mira Sen",List.of()));
        assertEquals(UNCERTAIN,ResumePreviewService.compareName(null,List.of("Mira Sen")));
        assertEquals(UNCERTAIN,ResumePreviewService.compareName("Mira Sen",List.of("Software Engineer","Mira Sen")));
    }
}

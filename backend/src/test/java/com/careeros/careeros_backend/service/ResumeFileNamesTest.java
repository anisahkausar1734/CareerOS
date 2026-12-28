package com.careeros.careeros_backend.service;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ResumeFileNamesTest {
    @Test void privateBasenameNeverRetainsPathControlOrDangerousSuffix(){
        assertEquals("Résumé (1).pdf",ResumeFileNames.safe("C:\\fakepath\\Résumé (1).PDF"));
        assertEquals("Version.pdf",ResumeFileNames.safe("/tmp/private/Version.pdf"));
        assertEquals("Name.pdf",ResumeFileNames.safe("C:Name.pdf"));
        assertEquals("safe_name.pdf",ResumeFileNames.safe("safe:name.pdf"));
        assertEquals("abc.pdf",ResumeFileNames.safe("a"+(char)0x202e+"b"+(char)0+"c.pdf"));
        assertEquals("resume.pdf",ResumeFileNames.safe("C%3A%5Cprivate%5Cname.pdf"));
        assertEquals("resume.pdf",ResumeFileNames.safe("file.pdf.exe"));
        assertEquals("resume.pdf",ResumeFileNames.safe("..pdf"));
        assertEquals("resume.pdf",ResumeFileNames.safe("NUL.pdf"));
        assertEquals("resume.pdf",ResumeFileNames.safe(null));
        assertTrue(ResumeFileNames.safe("a".repeat(500)+".pdf").length()<=115);
    }
}

package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.StudentProfileRequest;
import com.careeros.careeros_backend.dto.JobSearchRequest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class PrivateRecordInputValidationTest {
    @Test void optionalPhoneAndStudentIdAreFormatOnly(){
        assertNull(StudentProfileService.normalizeOptionalPhone(null));
        assertNull(StudentProfileService.normalizeOptionalPhone("  "));
        for(String valid:List.of("9876543210","+91 98765-43210","+1 202-555-0123","+442079460000"))
            assertEquals(valid,StudentProfileService.normalizeOptionalPhone(valid));
        for(String invalid:List.of("0000000000","+91 00000-00000","123456789","12345678901","+91 12345","+0 12345678","+++","98765--43210","91+9876543210","123abc","(123)4567890"))
            assertThrows(ResponseStatusException.class,()->StudentProfileService.normalizeOptionalPhone(invalid));
        assertEquals("AU/2028-01",StudentProfileService.normalizeStudentId("AU/2028-01"));
        assertNull(StudentProfileService.normalizeStudentId(" "));
        assertThrows(ResponseStatusException.class,()->StudentProfileService.normalizeStudentId("._/-"));
    }
    @Test void profileRequiresNameAndExplicitGoalButKeepsOptionalAndCustomGoal(){
        StudentProfileService.validateProfile(StudentProfileRequest.builder().fullName("अनिशा कुु").currentYear("first year").exploring(true).weeklyHours(0).skills(List.of("C++","C#","JavaScript")).build());
        StudentProfileService.validateProfile(StudentProfileRequest.builder().fullName("O’Connor").currentYear("Unknown").exploring(false).dreamRole("Custom architecture researcher").graduationYear(1900).weeklyHours(40).build());
        assertThrows(ResponseStatusException.class,()->StudentProfileService.validateProfile(StudentProfileRequest.builder().fullName("123").build()));
        assertThrows(ResponseStatusException.class,()->StudentProfileService.validateProfile(StudentProfileRequest.builder().fullName("Student\nName").build()));
        assertThrows(ResponseStatusException.class,()->StudentProfileService.validateProfile(StudentProfileRequest.builder().fullName("Student").currentYear("9th").build()));
        assertThrows(ResponseStatusException.class,()->StudentProfileService.validateProfile(StudentProfileRequest.builder().fullName("Student").exploring(false).dreamRole(" ").build()));
        assertThrows(ResponseStatusException.class,()->StudentProfileService.validateProfile(StudentProfileRequest.builder().fullName("Student").skills(List.of("Java","java")).build()));
        assertThrows(ResponseStatusException.class,()->StudentProfileService.validateProfile(StudentProfileRequest.builder().fullName("Student").skills(List.of(" ")).build()));
        assertThrows(ResponseStatusException.class,()->StudentProfileService.validateProfile(StudentProfileRequest.builder().fullName("Student").weeklyHours(41).build()));
    }
    @Test void labelsRequireMeaningfulTextWithoutRestrictingInternationalPunctuation(){
        for(String valid:List.of("C++ / .NET","R&D","東京","شركة، ٢","3M","Remote / Hybrid"))
            assertEquals(valid,PrivateRecordValidation.label(valid,150,"Label",true));
        assertNull(PrivateRecordValidation.label(" ",150,"Optional",false));
        for(String invalid:List.of("...","---","& / +"))
            assertThrows(ResponseStatusException.class,()->PrivateRecordValidation.label(invalid,150,"Label",false));
        StudentProfileService.validateProfile(StudentProfileRequest.builder().fullName("Student").graduationYear(2100).build());
        assertThrows(ResponseStatusException.class,()->StudentProfileService.validateProfile(StudentProfileRequest.builder().fullName("Student").graduationYear(2101).build()));
        assertThrows(ResponseStatusException.class,()->StudentProfileService.validateProfile(StudentProfileRequest.builder().fullName("Student").exploring(false).dreamRole("+++").build()));
    }
    @Test void repositoryIsExactGithubOrOptionalOtherHttpsAndDemoNeverFetched(){
        for(String valid:List.of("https://github.com/test-owner/repo.git/","https://gitlab.com/team/repo","https://example.test/demo?view=1"))
            assertEquals(valid,PrivateRecordValidation.repository(valid));
        assertNull(PrivateRecordValidation.repository(""));
        for(String invalid:List.of("http://github.com/owner/repo","https://github.com/owner","https://github.com/owner/repo/tree/main","https://github.com/owner/repo?foo=1","https://github.com/owner-/repo","https://github.com/ow--ner/repo","https://www.github.com/owner/repo","https://a:b@example.test/demo","https://127.0.0.1/path","https://host.internal/foo","https://example.test:99999/demo"))
            assertThrows(ResponseStatusException.class,()->PrivateRecordValidation.repository(invalid),invalid);
        assertThrows(ResponseStatusException.class,()->PrivateRecordValidation.https("https://host.local/test","Demo URL"));
        assertThrows(ResponseStatusException.class,()->PrivateRecordValidation.line("Project\nname",150,"Project name",true));
        assertEquals("Line 1\nLine 2",PrivateRecordValidation.optional("Line 1\nLine 2",3000,"Description"));
        assertThrows(ResponseStatusException.class,()->PrivateRecordValidation.uniqueTags(List.of("Java","java"),30,"Technology"));
        assertThrows(ResponseStatusException.class,()->PrivateRecordValidation.uniqueTags(List.of("Data Science","Data\u00a0Science"),30,"Technology"));
        assertThrows(ResponseStatusException.class,()->PrivateRecordValidation.uniqueTags(List.of("---"),30,"Technology"));
        assertEquals(List.of("C++","C#",".NET"),PrivateRecordValidation.uniqueTags(List.of("C++","C#",".NET"),30,"Technology"));
        assertThrows(ResponseStatusException.class,()->PrivateRecordValidation.identifier("bad/id"));
    }
    @Test void internshipRejectsInvalidEmploymentBeforeOverride(){
        JobSearchRequest r=new JobSearchRequest();r.setRole("Java Developer");r.setCity("India");r.setEmploymentType("INVALID");
        assertThrows(JSearchException.class,()->JSearchJobProvider.normalize(r,true));
        r.setEmploymentType("INTERN");assertEquals("INTERN",JSearchJobProvider.normalize(r,true).employment());
        assertThrows(JSearchException.class,()->JSearchJobProvider.normalize(null,false));
    }
}

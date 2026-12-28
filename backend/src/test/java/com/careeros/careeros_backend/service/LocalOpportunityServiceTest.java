package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.dto.*;
import com.careeros.careeros_backend.model.StudentProfile;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class LocalOpportunityServiceTest {
 @Test void ranksOnlyRecognizedLocalTitleTermsWithoutMutatingSharedListings() {
  var java=JobListing.builder().id("java").title("Java Backend Developer").build();
  var js=JobListing.builder().id("js").title("JavaScript Intern").build();
  var python=JobListing.builder().id("python").title("Python Intern").build();
  var p=StudentProfile.builder().dreamRole("Backend Developer").skills(List.of("Java","private student name")).build();
  var a=LocalOpportunityService.rank(List.of(js,python,java),p);
  assertEquals("java",a.get(0).getId());assertEquals(List.of("java"),a.get(0).getDeclaredSkillTerms());
  assertEquals(List.of("backend"),a.get(0).getRoleTerms());assertTrue(a.get(1).getDeclaredSkillTerms().isEmpty());
  assertNull(java.getDeclaredSkillTerms());
  var b=LocalOpportunityService.rank(List.of(js,python,java),StudentProfile.builder().skills(List.of("Python")).build());
  assertEquals("python",b.get(0).getId());assertEquals(List.of("python"),b.get(0).getDeclaredSkillTerms());
  assertEquals("java",a.get(0).getId());
 }
 @Test void allowlistRejectsUnrecognizedTextAndHandlesIndiaCities() {
  assertThrows(JSearchException.class,()->OpportunityCatalog.role("Fictional Student Name"));
  assertThrows(JSearchException.class,()->OpportunityCatalog.city("Private hostel address"));
  assertEquals("visakhapatnam",OpportunityCatalog.city("Visakhapatnam"));
  assertTrue(OpportunityCatalog.matchesCity("visakhapatnam","","Vizag, Andhra Pradesh"));
  assertFalse(OpportunityCatalog.matchesCity("visakhapatnam","Hyderabad","Telangana"));
  assertEquals("AI/ML Engineer",OpportunityCatalog.suggestedRole("Machine Learning Engineer"));
  assertEquals("mechanical engineer",OpportunityCatalog.role("Mechanical Engineer"));
  assertEquals("Civil Engineer",OpportunityCatalog.suggestedRole("civil engineer"));
  assertEquals("embedded systems engineer",OpportunityCatalog.role("Embedded Systems Engineer"));
  assertEquals("chemical engineer",OpportunityCatalog.role("Chemical Engineer"));
  assertThrows(JSearchException.class,()->OpportunityCatalog.role("Mechanical Engineer at private student name"));
 }
}

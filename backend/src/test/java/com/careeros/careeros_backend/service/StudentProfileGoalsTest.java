package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.StudentProfile;
import com.careeros.careeros_backend.dto.StudentProfileRequest;
import java.util.List;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
class StudentProfileGoalsTest {
    @Test void legacyReadsAndInvalidStoredListCannotOverridePrimary(){
        var p=StudentProfile.builder().nextGoal("LEARN_SKILLS").build();
        assertEquals(List.of("LEARN_SKILLS"),StudentProfileService.readNextGoals(p));
        p.setNextGoals(List.of("BUILD_PROJECTS","LEARN_SKILLS"));
        assertEquals(List.of("LEARN_SKILLS"),StudentProfileService.readNextGoals(p));
        p.setNextGoals(List.of("LEARN_SKILLS","NOT_SURE"));
        assertEquals(List.of("LEARN_SKILLS"),StudentProfileService.readNextGoals(p));
    }
    @Test void newListOrderedLegacyOmissionSameAndChangeAndClear(){
        var p=StudentProfile.builder().build();
        var r=StudentProfileRequest.builder().fullName("Test Student").nextGoals(List.of("BUILD_PROJECTS","LEARN_SKILLS")).build();
        StudentProfileService.validateProfile(r);StudentProfileService.applyGoal(p,r);
        assertEquals("BUILD_PROJECTS",p.getNextGoal());
        assertEquals(List.of("BUILD_PROJECTS","LEARN_SKILLS"),StudentProfileService.readNextGoals(p));
        r.setNextGoals(null);StudentProfileService.applyGoal(p,r);
        r.setNextGoal("BUILD_PROJECTS");StudentProfileService.applyGoal(p,r);
        assertEquals(2,StudentProfileService.readNextGoals(p).size());
        r.setNextGoal("NOT_SURE");StudentProfileService.applyGoal(p,r);
        assertEquals(List.of("NOT_SURE"),StudentProfileService.readNextGoals(p));
        r.setNextGoal("");StudentProfileService.applyGoal(p,r);
        assertEquals(List.of(),StudentProfileService.readNextGoals(p));assertNull(p.getNextGoal());
    }
    @Test void unknownDuplicateNullOversizeConflictAndUncertainExclusive(){
        var r=StudentProfileRequest.builder().fullName("Test Student").nextGoal("LEARN_SKILLS").build();
        for(var list:List.of(List.of("LEARN_SKILLS","NOT_SURE"),List.of("LEARN_SKILLS","LEARN_SKILLS"),List.of("LEARN_SKILLS","invalid"),Arrays.asList("LEARN_SKILLS",null),List.of("FIND_INTERNSHIP"),List.of("LEARN_SKILLS","BUILD_PROJECTS","EXPLORE_CAREERS","FIND_INTERNSHIP","PREPARE_PLACEMENTS","HIGHER_STUDIES","NOT_SURE"))){
            r.setNextGoals(list);assertThrows(ResponseStatusException.class,()->StudentProfileService.validateProfile(r));
        }
        r.setNextGoals(List.of());assertThrows(ResponseStatusException.class,()->StudentProfileService.validateProfile(r));
    }
}

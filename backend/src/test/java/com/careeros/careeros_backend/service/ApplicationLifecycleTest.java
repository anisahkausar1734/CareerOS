package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.dto.ApplicationRequest;
import com.careeros.careeros_backend.model.Application;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class ApplicationLifecycleTest {
    @Test void createUsesActualStageAndPrivateDetails(){
        var a=Application.builder().status("APPLIED").build();
        var r=new ApplicationRequest();r.setOpportunityType("INTERNSHIP");r.setPriority("HIGH");
        r.setTasks(List.of(new Application.Task("task","Prepare resume",null,false)));
        r.setRounds(List.of(new Application.Round("round","Technical","TECHNICAL_INTERVIEW",null,"SCHEDULED",null)));
        r.setOffer(new Application.Offer("Student-entered",null,null,"Fictional terms"));
        ApplicationLifecycle.initialize(a,r);
        assertEquals(1L,a.getRevision());assertFalse(a.getArchived());assertEquals("INTERNSHIP",a.getOpportunityType());
        assertEquals(1,a.getTasks().size());assertEquals(1,a.getRounds().size());assertNotNull(a.getOffer());
        assertNull(a.getStatusHistory().get(0).from());assertEquals("APPLIED",a.getStatusHistory().get(0).to());
    }
    @Test void revisionsAndOmittedFields(){
        var a=Application.builder().status("SAVED").build();assertEquals(0,ApplicationLifecycle.expected(a,0L,true));
        assertEquals(400,assertThrows(ResponseStatusException.class,()->ApplicationLifecycle.expected(a,null,true)).getStatusCode().value());
        assertEquals(409,assertThrows(ResponseStatusException.class,()->ApplicationLifecycle.expected(a,1L,true)).getStatusCode().value());
        var r=new ApplicationRequest();r.setOffer(null);r.setTasks(null);var u=new Update();
        ApplicationLifecycle.applyLifecycle(r,u);ApplicationLifecycle.recordTransition(a,"APPLIED",u);
        var set=(Document)u.getUpdateObject().get("$set");
        assertFalse(set.containsKey("priority"));assertTrue(set.containsKey("offer"));assertNull(set.get("offer"));assertEquals(List.of(),set.get("tasks"));
        var history=(List<?>)set.get("statusHistory");assertEquals(1,history.size());assertEquals("SAVED",((Application.StatusTransition)history.get(0)).from());
    }
    @Test void noSameStatusTransitionAndRejectInvalidData(){
        var a=Application.builder().status("SAVED").build();var u=new Update();ApplicationLifecycle.recordTransition(a,"SAVED",u);
        assertTrue(u.getUpdateObject().isEmpty());
        var task=new Application.Task("t","Prepare",null,false);
        assertThrows(ResponseStatusException.class,()->ApplicationLifecycle.tasks(List.of(task,task)));
        assertThrows(ResponseStatusException.class,()->ApplicationLifecycle.date(LocalDate.of(2101,1,1)));
        assertThrows(ResponseStatusException.class,()->ApplicationLifecycle.rounds(List.of(new Application.Round("r","Round","GUESS",null,"SCHEDULED",null))));
    }
    @Test void rejectsUnexpectedNestedJson(){
        var mapper=new ObjectMapper();
        assertDoesNotThrow(()->ApplicationRequest.validateJsonShape(mapper.readTree("{\"tasks\":[{\"id\":\"t\",\"title\":\"Prepare\",\"completed\":false}],\"expectedRevision\":0}")));
        for(String json:List.of("{\"ownerAccountId\":\"other\"}","{\"revision\":3}","{\"statusHistory\":[]}","{\"archived\":\"false\"}","{\"expectedRevision\":\"1\"}","{\"tasks\":[{\"id\":\"t\",\"title\":\"Prepare\",\"completed\":1}]}","{\"offer\":{\"salaryPrediction\":10}}"))
            assertThrows(ResponseStatusException.class,()->ApplicationRequest.validateJsonShape(mapper.readTree(json)));
    }
    @Test void jacksonBindingPreservesOmittedVersusExplicitlyClearedLifecycleFields(){
        var mapper=new ObjectMapper();
        var input=mapper.readValue("{\"company\":\"Fictional\",\"role\":\"Intern\",\"status\":\"SAVED\",\"expectedRevision\":0,\"priority\":null,\"tasks\":[{\"id\":\"t\",\"title\":\"Prepare\",\"completed\":false}]}",ApplicationRequest.class);
        assertEquals(0L,input.getExpectedRevision());assertTrue(input.has("priority"));assertNull(input.getPriority());
        assertTrue(input.has("tasks"));assertEquals("t",input.getTasks().get(0).id());assertFalse(input.has("offer"));assertFalse(input.has("archived"));
    }
    @Test void nestedExportDoesNotPassUnknownFields(){
        var raw=new Document("id","t").append("title","Prepare").append("completed",true).append("unknown","DO_NOT_EXPORT");
        var list=(List<?>)ApplicationLifecycle.exportNested("tasks",List.of(raw));
        assertEquals(1,list.size());assertEquals(Set.of("id","title","completed"),((Map<?,?>)list.get(0)).keySet());
        assertNull(ApplicationLifecycle.exportNested("tasks",Collections.nCopies(31,raw)));
    }
}

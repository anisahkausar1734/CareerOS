package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.dto.ApplicationRequest;
import com.careeros.careeros_backend.model.Application;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ApplicationOrganizationTest {
    @Test void tagValidationNormalizesAndRejectsDuplicatesControls(){
        assertEquals(List.of("Research","Priority"),ApplicationLifecycle.tags(List.of(" Research ","Priority")));
        assertThrows(ResponseStatusException.class,()->ApplicationLifecycle.tags(List.of("Java"," java ")));
        assertThrows(ResponseStatusException.class,()->ApplicationLifecycle.tags(List.of("x\n")));
        assertThrows(ResponseStatusException.class,()->ApplicationLifecycle.tags(List.of("x\u202e")));
        assertThrows(ResponseStatusException.class,()->ApplicationLifecycle.tags(List.of(" ")));
        assertThrows(ResponseStatusException.class,()->ApplicationLifecycle.tags(List.of("x".repeat(41))));
        assertThrows(ResponseStatusException.class,()->ApplicationLifecycle.tags(java.util.stream.IntStream.range(0,11).mapToObj(i->"t"+i).toList()));
        assertEquals(0,ApplicationLifecycle.reminderLeadDays(0));assertEquals(30,ApplicationLifecycle.reminderLeadDays(30));
        assertThrows(ResponseStatusException.class,()->ApplicationLifecycle.reminderLeadDays(-1));
        assertThrows(ResponseStatusException.class,()->ApplicationLifecycle.reminderLeadDays(31));
    }
    @Test void omittedFieldsRemainUnsetAndExplicitClearIsDistinct(){
        var row=Application.builder().status("SAVED").build();var req=new ApplicationRequest();ApplicationLifecycle.initialize(row,req);
        assertNull(row.getTags());assertNull(row.getPinned());assertNull(row.getReminderLeadDays());
        var u=new Update();ApplicationLifecycle.applyLifecycle(req,u);assertTrue(u.getUpdateObject().isEmpty());
        req.setTags(null);req.setPinned(null);req.setReminderLeadDays(null);ApplicationLifecycle.applyLifecycle(req,u);
        Document set=(Document)u.getUpdateObject().get("$set");assertEquals(List.of(),set.get("tags"));assertEquals(false,set.get("pinned"));
        assertTrue(set.containsKey("reminderLeadDays"));assertNull(set.get("reminderLeadDays"));
    }
    @Test void strictJsonShapeAndPresence(){
        var mapper=new ObjectMapper();
        for(String invalid:List.of("{\"tags\":[1]}","{\"tags\":[null]}","{\"pinned\":\"true\"}","{\"reminderLeadDays\":\"1\"}","{\"reminderLeadDays\":1.5}"))
            assertThrows(ResponseStatusException.class,()->ApplicationRequest.validateJsonShape(mapper.readTree(invalid)));
        var req=mapper.readValue("{\"tags\":[\"Research\"],\"pinned\":false,\"reminderLeadDays\":null}",ApplicationRequest.class);
        assertTrue(req.hasLifecycleFields());assertTrue(req.has("reminderLeadDays"));assertNull(req.getReminderLeadDays());assertFalse(req.getPinned());
        assertFalse(req.has("requirements"));assertFalse(req.hasAdvancedDetails());
    }
    @Test void exportBoundsAndMongoMappingRoundTrip()throws Exception{
        assertEquals(List.of("Research"),ApplicationLifecycle.exportOrganization("tags",List.of(" Research ")));
        assertNull(ApplicationLifecycle.exportOrganization("tags",List.of("x","X")));assertNull(ApplicationLifecycle.exportOrganization("tags",List.of(1)));
        assertEquals(false,ApplicationLifecycle.exportOrganization("pinned",false));assertNull(ApplicationLifecycle.exportOrganization("pinned","false"));
        assertEquals(0,ApplicationLifecycle.exportOrganization("reminderLeadDays",0));assertNull(ApplicationLifecycle.exportOrganization("reminderLeadDays",31));
        var conversions=org.springframework.data.mongodb.core.convert.MongoCustomConversions.create(adapter->{});
        var context=new org.springframework.data.mongodb.core.mapping.MongoMappingContext();context.setSimpleTypeHolder(conversions.getSimpleTypeHolder());context.afterPropertiesSet();
        var converter=new org.springframework.data.mongodb.core.convert.MappingMongoConverter(org.springframework.data.mongodb.core.convert.NoOpDbRefResolver.INSTANCE,context);converter.setCustomConversions(conversions);converter.afterPropertiesSet();
        var row=Application.builder().id("fixture").tags(List.of("Research")).pinned(true).reminderLeadDays(0).build();
        Document raw=new Document();converter.write(row,raw);var restored=converter.read(Application.class,raw);
        assertEquals(row.getTags(),restored.getTags());assertEquals(row.getPinned(),restored.getPinned());assertEquals(0,restored.getReminderLeadDays());
    }
}

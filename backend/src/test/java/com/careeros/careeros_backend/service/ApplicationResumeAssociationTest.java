package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.ApplicationRequest;
import com.careeros.careeros_backend.model.Application;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ApplicationResumeAssociationTest {
    @Test void exactRequestShapesRejectInjectedFields(){
        var mapper=new ObjectMapper();
        assertDoesNotThrow(()->ApplicationResumeAssociationService.validateRequest(mapper.readTree("{\"expectedRevision\":1,\"action\":\"SELECT\",\"sourceType\":\"PRIMARY\",\"recordId\":null,\"versionToken\":\"abc\"}"),false));
        for(String invalid:List.of("{\"action\":\"SELECT\",\"expectedRevision\":1,\"sourceType\":\"PRIMARY\",\"versionToken\":\"abc\"}",
          "{\"action\":\"CONFIRM_SUBMITTED\",\"expectedRevision\":1,\"versionToken\":\"abc\"}",
          "{\"action\":\"CLEAR_SELECTION\",\"expectedRevision\":\"1\"}",
          "{\"action\":\"CONFIRM_SUBMITTED\",\"expectedRevision\":1,\"status\":\"APPLIED\"}"))
            assertThrows(ResponseStatusException.class,()->ApplicationResumeAssociationService.validateRequest(mapper.readTree(invalid),false));
        assertDoesNotThrow(()->ApplicationResumeAssociationService.validateRequest(mapper.readTree("{\"expectedRevision\":1,\"requirements\":null}"),true));
        assertThrows(ResponseStatusException.class,()->ApplicationResumeAssociationService.validateRequest(mapper.readTree("{\"expectedRevision\":1,\"requirements\":true}"),true));
    }
    @Test void exportReferenceOmitsPrivateTokenAndRawFields(){
        var raw=new Document("sourceType","PRIMARY").append("recordId",null).append("fileName","fictional.pdf")
            .append("uploadedAt",Date.from(Instant.parse("2026-12-01T00:00:00Z")))
            .append("submittedConfirmedAt",Date.from(Instant.parse("2026-12-02T00:00:00Z")))
            .append("versionToken","f".repeat(64)).append("ownerAccountId","never-export").append("pdfBytes",new byte[]{1});
        var safe=(Map<?,?>)ApplicationResumeAssociationService.exportReference(raw);
        assertEquals(Set.of("sourceType","recordId","fileName","uploadedAt","submittedConfirmedAt"),safe.keySet());
        assertEquals("fictional.pdf",safe.get("fileName"));
        assertNull(ApplicationResumeAssociationService.exportReference(new Document("sourceType","UNKNOWN")));
    }
    @Test void generalRowJsonHidesBothSlots(){
        var ref=new Application.ResumeReference("PRIMARY",null,"fictional.pdf",LocalDateTime.of(2026,12,1,1,1),null,"a".repeat(64));
        var app=Application.builder().company("Synthetic").selectedResume(ref).submittedResume(ref).build();
        var mapper=new ObjectMapper();var json=mapper.valueToTree(app);
        assertFalse(json.has("selectedResume"));assertFalse(json.has("submittedResume"));assertFalse(ref.toString().contains("a".repeat(64)));
    }
    @Test void mongoMappingRoundTripRetainsPrivateDigestWithoutExposingItInJson() throws Exception {
        var conversions=org.springframework.data.mongodb.core.convert.MongoCustomConversions.create(adapter->{});
        var context=new org.springframework.data.mongodb.core.mapping.MongoMappingContext();
        context.setSimpleTypeHolder(conversions.getSimpleTypeHolder());context.afterPropertiesSet();
        var converter=new org.springframework.data.mongodb.core.convert.MappingMongoConverter(
            org.springframework.data.mongodb.core.convert.NoOpDbRefResolver.INSTANCE,context);
        converter.setCustomConversions(conversions);converter.afterPropertiesSet();
        var ref=new Application.ResumeReference("PRIMARY",null,"fictional.pdf",LocalDateTime.of(2026,12,1,1,1),Instant.parse("2026-12-02T00:00:00Z"),"b".repeat(64));
        var app=Application.builder().id("synthetic").email("fixture@example.test").ownerAccountId("owner").selectedResume(ref).submittedResume(ref).revision(2L).build();
        Document raw=new Document();converter.write(app,raw);
        assertEquals("b".repeat(64),((Document)raw.get("selectedResume")).getString("versionToken"));
        var restored=converter.read(Application.class,raw);
        assertEquals(ref,restored.getSelectedResume());assertEquals(ref,restored.getSubmittedResume());assertEquals(2L,restored.getRevision());
        var json=new ObjectMapper().valueToTree(restored);
        assertFalse(json.has("selectedResume"));assertFalse(json.has("submittedResume"));assertFalse(json.toString().contains("b".repeat(64)));
    }
    @Test void requirementsBoundAndExplicitClear(){
        var request=new ApplicationRequest();request.setRequirements("  Java required  ");
        var u=new org.springframework.data.mongodb.core.query.Update();ApplicationLifecycle.applyLifecycle(request,u);
        assertEquals("Java required",((Document)u.getUpdateObject().get("$set")).get("requirements"));
        request.setRequirements(null);u=new org.springframework.data.mongodb.core.query.Update();ApplicationLifecycle.applyLifecycle(request,u);
        assertTrue(((Document)u.getUpdateObject().get("$set")).containsKey("requirements"));
        assertNull(((Document)u.getUpdateObject().get("$set")).get("requirements"));
        request.setRequirements("a".repeat(5001));
        var invalid=new org.springframework.data.mongodb.core.query.Update();
        assertThrows(ResponseStatusException.class,()->ApplicationLifecycle.applyLifecycle(request,invalid));
    }
}

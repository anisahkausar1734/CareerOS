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

class ApplicationAdvancedDetailsTest {
    static final LocalDate DAY=LocalDate.of(2026,12,1);
    static Application.Contact contact(){return new Application.Contact("c","Fictional",null,null,"fixture@example.test","https://example.test/profile",null);}
    static Application.Communication communication(String contactId){return new Application.Communication("m",DAY,"Email","Update",null,contactId,null,null,true);}
    static Application.RoundReflection reflection(String roundId){return new Application.RoundReflection("f",roundId,DAY,"Java",null,null,null,"STUDENT");}
    static Application.OfferDetails offer(String amount,String currency){return new Application.OfferDetails(amount,currency,"MONTH","STIPEND","RECEIVED",DAY,null,null,null,null,null,null);}
    @Test void omittedLegacyFieldsRemainNullAndExplicitNullClears(){
        var input=new ApplicationRequest();var row=new Application();ApplicationAdvancedDetails.initialize(row,input);
        assertNull(row.getContacts());assertNull(row.getOfferDetails());assertNull(row.getOpportunityDetails());
        row.setContacts(List.of(contact()));row.setOfferDetails(offer("12500.50","INR"));
        var update=new Update();ApplicationAdvancedDetails.apply(row,input,update);assertTrue(update.getUpdateObject().isEmpty());
        input.setContacts(null);input.setOfferDetails(null);ApplicationAdvancedDetails.apply(row,input,update);
        var set=(Document)update.getUpdateObject().get("$set");assertEquals(List.of(),set.get("contacts"));assertNull(set.get("offerDetails"));
    }
    @Test void linkedDeletionNeedsExplicitUnlink(){
        var row=Application.builder().contacts(List.of(contact())).communications(List.of(communication("c")))
            .rounds(List.of(new Application.Round("r","Round","TECHNICAL",DAY,"COMPLETED",null))).roundReflections(List.of(reflection("r"))).build();
        var input=new ApplicationRequest();input.setContacts(List.of());
        assertThrows(ResponseStatusException.class,()->ApplicationAdvancedDetails.apply(row,input,new Update()));
        input.setCommunications(List.of(communication(null)));input.setRounds(List.of());
        assertThrows(ResponseStatusException.class,()->ApplicationAdvancedDetails.apply(row,input,new Update()));
        input.setRoundReflections(List.of(reflection(null)));
        assertDoesNotThrow(()->ApplicationAdvancedDetails.apply(row,input,new Update()));
    }
    @Test void strictNestedShapeAndNumericTypes(){
        var mapper=new ObjectMapper();
        for(String invalid:List.of("{\"offerDetails\":{\"amount\":100}}","{\"opportunityDetails\":{\"weeklyHours\":\"10\"}}",
            "{\"contacts\":[{\"id\":\"c\",\"name\":\"X\",\"secret\":\"x\"}]}","{\"communications\":[{\"id\":\"m\",\"date\":\"2026-01-01\",\"channel\":\"Email\",\"subject\":\"Update\",\"responseRecorded\":1}]}",
            "{\"roundReflections\":[{\"id\":\"f\",\"topics\":[\"Java\"]}]}"))
            assertThrows(ResponseStatusException.class,()->ApplicationRequest.validateJsonShape(mapper.readTree(invalid)));
        var request=mapper.readValue("{\"opportunityDetails\":null,\"contacts\":[],\"offerDetails\":{\"amount\":\"12500.50\",\"currency\":\"INR\"}}",ApplicationRequest.class);
        assertTrue(request.hasAdvancedDetails());assertTrue(request.has("opportunityDetails"));assertFalse(request.has("communications"));assertEquals("12500.50",request.getOfferDetails().amount());
    }
    @Test void rejectsMalformedMoneyAndContactAndBounds(){
        var input=new ApplicationRequest();var row=new Application();
        for(String money:List.of("-1","1,000","1.234","100000000000000","₹100","1e3")){
            input.setOfferDetails(offer(money,"INR"));assertThrows(ResponseStatusException.class,()->ApplicationAdvancedDetails.initialize(row,input));
        }
        input.setOfferDetails(offer("12500.50","INR"));input.setContacts(List.of(new Application.Contact("x","Fictional",null,null,"invalid",null,null)));
        assertThrows(ResponseStatusException.class,()->ApplicationAdvancedDetails.initialize(row,input));
        input.setContacts(List.of(contact(),contact()));assertThrows(ResponseStatusException.class,()->ApplicationAdvancedDetails.initialize(row,input));
        input.setContacts(List.of(contact()));input.setCommunications(List.of(communication("other")));
        assertThrows(ResponseStatusException.class,()->ApplicationAdvancedDetails.initialize(row,input));
    }
    @Test void actualEventDatesCannotBeFutureButScheduledDatesCan(){
        LocalDate tomorrow=LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(1);
        var r=new ApplicationRequest();var row=new Application();
        r.setCommunications(List.of(new Application.Communication("m",tomorrow,"Email","Update",null,null,null,false,true)));
        assertThrows(ResponseStatusException.class,()->ApplicationAdvancedDetails.initialize(row,r));
        r.setCommunications(List.of(new Application.Communication("m",DAY,"Email","Update",null,null,tomorrow,false,true)));
        r.setRoundReflections(List.of(new Application.RoundReflection("r",null,tomorrow,null,null,null,null,null)));
        assertThrows(ResponseStatusException.class,()->ApplicationAdvancedDetails.initialize(row,r));
        r.setRoundReflections(null);r.setOfferDetails(new Application.OfferDetails(null,null,null,null,null,tomorrow,null,null,null,null,null,null));
        assertThrows(ResponseStatusException.class,()->ApplicationAdvancedDetails.initialize(row,r));
        r.setOfferDetails(null);assertDoesNotThrow(()->ApplicationAdvancedDetails.initialize(row,r));
    }
    @Test void exportIsExplicitAndRoundTripsTypedFields() throws Exception {
        var raw=new Document("id","c").append("name","Fictional").append("email","fixture@example.test").append("unknown","private-token");
        var result=(List<?>)ApplicationAdvancedDetails.export("contacts",List.of(raw));
        assertEquals(Set.of("id","name","email"),((Map<?,?>)result.get(0)).keySet());
        var comm=new Document("id","m").append("date","2026-12-01").append("channel","Email").append("subject","Update").append("responseRecorded",true).append("rawEmailBody","not exported");
        assertEquals(Set.of("id","date","channel","subject","responseRecorded"),((Map<?,?>)((List<?>)ApplicationAdvancedDetails.export("communications",List.of(comm))).get(0)).keySet());
        var conversions=org.springframework.data.mongodb.core.convert.MongoCustomConversions.create(adapter->{});
        var context=new org.springframework.data.mongodb.core.mapping.MongoMappingContext();context.setSimpleTypeHolder(conversions.getSimpleTypeHolder());context.afterPropertiesSet();
        var converter=new org.springframework.data.mongodb.core.convert.MappingMongoConverter(org.springframework.data.mongodb.core.convert.NoOpDbRefResolver.INSTANCE,context);converter.setCustomConversions(conversions);converter.afterPropertiesSet();
        var app=Application.builder().id("fixture").contacts(List.of(contact())).communications(List.of(communication("c"))).roundReflections(List.of(reflection(null))).offerDetails(offer("12500.50","INR")).build();
        Document stored=new Document();converter.write(app,stored);var read=converter.read(Application.class,stored);
        assertEquals(app.getContacts(),read.getContacts());assertEquals(app.getCommunications(),read.getCommunications());assertEquals(app.getRoundReflections(),read.getRoundReflections());assertEquals(app.getOfferDetails(),read.getOfferDetails());
        assertTrue(new ObjectMapper().valueToTree(read).has("communications"));assertFalse(contact().toString().contains("fixture@example.test"));
    }
}

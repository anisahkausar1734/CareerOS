package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.repository.UserRepository;
import java.util.*;
import java.util.stream.Stream;
import org.bson.Document;
import org.junit.jupiter.api.*;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class HostedFullPrivacyExportTest {
    final String EMAIL="fictional@example.test",ID="0123456789abcdef01234567";
    final MongoTemplate mongo=mock(MongoTemplate.class);
    final LocalPrivacyService service=new LocalPrivacyService(mongo,mock(UserRepository.class),mock(PasswordEncoder.class),false);
    final Date consent=new Date(1L);
    @BeforeEach void start(){OwnerTestContext.bind(User.builder().id(ID).email(EMAIL).isActive(true).authVersion(4L).ownershipSchema(1).build());}
    @AfterEach void clear(){OwnerTestContext.clear();}
    Document user(){return new Document("_id",ID).append("email",EMAIL).append("isActive",true).append("authVersion",4L).append("ownershipSchema",1).append("isEmailVerified",true).append("betaPrivacyVersion","full-v1").append("betaAdultAcceptedAt",consent).append("betaConsentAt",consent).append("password","SECRET");}
    Document child(){return new Document("email",EMAIL).append("ownerAccountId",ID);}
    void fixture(){
        doAnswer(call->{
            String name=call.getArgument(2);Query q=call.getArgument(0);
            assertEquals(EMAIL,q.getQueryObject().get("email"));
            assertTrue(LocalPrivacyService.FULL_PRIVATE.contains(name));
            if(name.equals("users"))return Stream.of(user());
            assertEquals(ID,q.getQueryObject().get("ownerAccountId"));
            if(name.equals("resume_portfolio"))return Stream.of(child().append("fileName","Fictional.pdf").append("resumeText","fictional text").append("pdfBytes","SECRET"));
            if(name.equals("career_ai_copilot_results"))return Stream.of(child().append("resultId","fictional-result").append("model","openai/gpt-oss-20b").append("status","SUCCEEDED").append("answer",new Document("answer","Practice fictional SQL.").append("nextSteps",List.of()).append("uncertainties",List.of())).append("fingerprint","SECRET").append("operations",List.of("SECRET")));
            if(name.equals("applications"))return Stream.of(child().append("company","Fictional company").append("role","Tester"));
            return Stream.empty();
        }).when(mongo).stream(any(Query.class),eq(Document.class),anyString());
        when(mongo.exists(any(Query.class),eq("users"))).thenReturn(true);
    }
    @Test void fullExportExactCollectionSetOwnConsentAndPrivatePdfMetadata(){
        fixture();var out=service.exportFull(EMAIL);
        var keys=new HashSet<>(LocalPrivacyService.FULL_PRIVATE);keys.add("scope");
        assertEquals(keys,out.keySet());
        String serialized=new tools.jackson.databind.ObjectMapper().writeValueAsString(out);
        assertTrue(serialized.contains("full-v1"));assertTrue(serialized.contains("betaConsentAt"));assertTrue(serialized.contains("fictional text"));assertTrue(serialized.contains("Fictional company"));assertTrue(serialized.contains("Practice fictional SQL."));assertFalse(out.containsKey("career_ai_conversations"));assertFalse(out.containsKey("career_ai_quota"));
        assertFalse(serialized.contains("SECRET"));assertFalse(serialized.contains("ownerAccountId"));assertFalse(serialized.contains(ID));
        verify(mongo,times(LocalPrivacyService.FULL_PRIVATE.size())).stream(any(Query.class),eq(Document.class),anyString());
        verify(mongo).exists(argThat(q->"full-v1".equals(q.getQueryObject().get("betaPrivacyVersion"))),eq("users"));
    }
    @Test void foreignOwnerAndWithdrawnOrWrongConsentFailClosed(){
        fixture();doAnswer(x->Stream.of(child().append("ownerAccountId","wrong"))).when(mongo).stream(any(Query.class),eq(Document.class),eq("resumes"));
        assertThrows(ResponseStatusException.class,()->service.exportFull(EMAIL));
        fixture();doAnswer(x->Stream.of(user().append("betaPrivacyVersion","beta-v1"))).when(mongo).stream(any(Query.class),eq(Document.class),eq("users"));
        assertThrows(ResponseStatusException.class,()->service.exportFull(EMAIL));
        fixture();when(mongo.exists(any(Query.class),eq("users"))).thenReturn(false);
        assertThrows(ResponseStatusException.class,()->service.exportFull(EMAIL));
    }
}

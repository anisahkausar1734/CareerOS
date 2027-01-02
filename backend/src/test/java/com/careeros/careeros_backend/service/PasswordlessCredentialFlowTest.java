package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.*;
import com.careeros.careeros_backend.model.*;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.*;
import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

/** Actual token and credential adapters with a transactional test double at the Mongo boundary. */
class PasswordlessCredentialFlowTest {
    @Test void pendingCredentialBecomesVerifiedOnlyByExactUnexpiredSingleUseTokenAndCas() {
        String email="passwordless@example.test", password="SyntheticFinalPassword123!", old="IgnoredSignupPassword123!";
        var users=mock(UserRepository.class);var mongo=mock(MongoTemplate.class);var mail=mock(AccountMailDelivery.class);
        var policy=new LocalAccountPolicy("127.0.0.1",true,"");
        var encoder=new BCryptPasswordEncoder(4);
        var row=new AtomicReference<User>();var token=new AtomicReference<AccountToken>();var delivered=new AtomicReference<String>();
        when(users.existsByEmail(email)).thenAnswer(i->row.get()!=null);
        when(users.findByEmail(email)).thenAnswer(i->Optional.ofNullable(row.get()));
        when(users.save(any(User.class))).thenAnswer(i->{User u=i.getArgument(0);u.setId("fixture-owner");row.set(u);return u;});
        when(mail.availableFor(email)).thenReturn(true);
        doAnswer(i->{delivered.set(i.getArgument(2));return null;}).when(mail).send(eq(email),eq("VERIFY"),anyString());
        when(mongo.save(any(AccountToken.class))).thenAnswer(i->{AccountToken value=i.getArgument(0);token.set(value);return value;});
        when(mongo.findAndRemove(any(Query.class),eq(AccountToken.class))).thenAnswer(i->{
            Document q=((Query)i.getArgument(0)).getQueryObject();AccountToken value=token.get();
            if(value==null||!value.purpose().equals(q.getString("purpose"))||!value.digest().equals(q.getString("digest"))
                ||!value.expiresAt().isAfter((Instant)((Document)q.get("expiresAt")).get("$gt")))return null;
            return token.compareAndSet(value,null)?value:null;
        });
        when(mongo.updateFirst(any(Query.class),any(Update.class),eq(User.class))).thenAnswer(i->{
            User u=row.get();Document q=((Query)i.getArgument(0)).getQueryObject();
            List<?> and=(List<?>)q.get("$and");
            assertEquals("fixture-owner",((Document)and.get(0)).getString("_id"));
            assertEquals(Boolean.TRUE,((Document)and.get(1)).getBoolean("isActive"));
            List<?> versions=(List<?>)((Document)and.get(2)).get("$or");
            assertEquals(0L,((Document)versions.get(0)).get("authVersion"));
            assertTrue(((Document)versions.get(1)).containsKey("authVersion"));
            if(!Boolean.TRUE.equals(u.getIsActive())||AccountCredentialStore.version(u)!=0L)return UpdateResult.acknowledged(0,0L,null);
            Document values=(Document)((Update)i.getArgument(1)).getUpdateObject().get("$set");
            u.setPassword(values.getString("password"));u.setAuthVersion((Long)values.get("authVersion"));u.setIsEmailVerified(values.getBoolean("isEmailVerified"));
            return UpdateResult.acknowledged(1,1L,null);
        });
        var actions=new AccountActionsService(users,new AccountTokenStore(mongo),new AccountCredentialStore(mongo),mail,encoder,policy);
        var auth=new AuthService(users,encoder,policy,actions);
        auth.signup(SignupRequest.builder().email(email).fullName("Fictional student").password(old).build());
        assertNotNull(row.get().getPassword());assertFalse(encoder.matches(old,row.get().getPassword()));assertFalse(row.get().getIsEmailVerified());
        assertThrows(ResponseStatusException.class,()->auth.login(LoginRequest.builder().email(email).password(old).build()));
        String expired=delivered.get();AccountToken first=token.get();
        assertNotEquals(expired,first.digest());assertEquals("fixture-owner",first.accountId());assertEquals(0L,first.authVersion());
        token.set(new AccountToken(first.id(),first.email(),first.accountId(),first.purpose(),first.digest(),first.authVersion(),Instant.now().minusSeconds(1)));
        assertThrows(ResponseStatusException.class,()->actions.verify(expired,password));
        actions.requestVerification(email);String valid=delivered.get();
        assertNotEquals(expired,valid);assertThrows(ResponseStatusException.class,()->actions.verify(expired,password));
        actions.verify(valid,password);
        assertTrue(row.get().getIsEmailVerified());assertEquals(1L,row.get().getAuthVersion());assertTrue(encoder.matches(password,row.get().getPassword()));
        assertThrows(ResponseStatusException.class,()->actions.verify(valid,password));
        assertThrows(ResponseStatusException.class,()->auth.login(LoginRequest.builder().email(email).password(old).build()));
        assertTrue(auth.login(LoginRequest.builder().email(email).password(password).build()).response().isSuccess());
        verify(mongo,times(1)).updateFirst(any(Query.class),any(Update.class),eq(User.class));
    }
}

package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.config.HostedBetaPolicy;
import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.*;
import org.bson.Document;
import org.springframework.core.env.Environment;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;

@Service
public class HostedBetaAccountService {
    static final String CLAIMS="beta_invitation_claims";
    private final HostedBetaPolicy beta;
    private final MongoTemplate mongo;
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final AccountActionsService actions;
    private final LocalAccountPolicy accounts;
    @org.springframework.beans.factory.annotation.Autowired
    public HostedBetaAccountService(Environment env,MongoTemplate mongo,UserRepository users,PasswordEncoder passwords,AccountActionsService actions,LocalAccountPolicy accounts){
        this(HostedBetaPolicy.from(env),mongo,users,passwords,actions,accounts);
    }
    HostedBetaAccountService(HostedBetaPolicy beta,MongoTemplate mongo,UserRepository users,PasswordEncoder passwords,AccountActionsService actions,LocalAccountPolicy accounts){
        this.beta=beta;this.mongo=mongo;this.users=users;this.passwords=passwords;this.actions=actions;this.accounts=accounts;
    }
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties({"password"})
    public record Signup(String email,String fullName,String inviteToken,Boolean adult,String privacyVersion){@Override public String toString(){return "BetaSignup[redacted]";}}
    public record Withdrawal(String currentPassword,String confirmation){@Override public String toString(){return "BetaWithdrawal[redacted]";}}
    public record Status(boolean enabled,Instant expiresAt,String privacyVersion,String contact,List<String> features,String release,boolean emailAllowlistedSignup){}
    public Status status(){
        return beta.active()?new Status(true,beta.expiresAt(),beta.privacyVersion(),beta.contact(),beta.features(),beta.full()?"full-invite":"restricted-beta",beta.emailAllowlistedSignup()):new Status(false,null,null,null,List.of(),null,false);
    }
    private void active(){if(!beta.enabled()||!beta.active())throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Invite-only beta is unavailable.");}
    private static ResponseStatusException rejected(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invitation could not be accepted. Contact the beta operator if needed.");}
    public void signup(Signup request){
        active();
        if(request==null||!Boolean.TRUE.equals(request.adult())||!Objects.equals(beta.privacyVersion(),request.privacyVersion()))throw rejected();
        String email=AccountAccess.normalize(request.email());
        boolean emailOnly=beta.emailAllowlistedSignup();
        if(!AuthInputPolicy.validEmail(email))throw rejected();
        String name=emailOnly?AuthInputPolicy.confirmedSignupName(request.fullName()):AuthInputPolicy.signupName(request.fullName());
        if(emailOnly){
            if(request.inviteToken()!=null)throw rejected();
            // A valid but unapproved address has the same public response, and no storage/mail.
            if(!beta.permitsAddress(email))return;
        }else if(!beta.permitsAddress(email)||!beta.acceptsInvite(email,request.inviteToken()))throw rejected();
        String digest=beta.inviteDigest(email);
        if(digest==null||!digest.matches("[a-f0-9]{64}"))throw rejected();
        Instant accepted=Instant.now();
        // A unique _id reservation before user insertion is never
        // automatically undone, even if outcome is ambiguous. A separately audited
        // operator action can resolve a failed reservation; retries cannot reuse it.
        try{mongo.insert(new Document("_id",AuthDigests.sha256("beta-invite|"+email)).append("inviteDigest",digest).append("recipientHash",AuthDigests.sha256(email)).append("claimedAt",Date.from(accepted)),CLAIMS);}
        catch(DuplicateKeyException replay){if(emailOnly)return;throw rejected();}
        active();
        String pendingHash=AuthService.unusablePasswordHash(passwords);
        active();
        User user=User.builder().fullName(name).email(email).password(pendingHash).role("STUDENT")
            .experienceLevel("Beginner").skills(new ArrayList<>()).interests(new ArrayList<>())
            .isActive(true).isEmailVerified(false).authVersion(0L).ownershipSchema(OwnerScope.CURRENT_SCHEMA)
            .deletionPending(false).betaPrivacyVersion(beta.privacyVersion())
            .betaSignupAttestedAt(emailOnly?accepted:null).betaAdultAcceptedAt(emailOnly?null:accepted).betaConsentAt(emailOnly?null:accepted)
            .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build();
        try{users.insert(user);}catch(DuplicateKeyException existing){if(emailOnly)return;throw rejected();}
        // Verification delivery is non-enumerating with explicit account scope and
        // existing durable mail budget. No password or invitation enters email.
        actions.requestVerification(email);
    }
    public void withdraw(String email,Withdrawal request){
        active();OwnerScope.Identity owner=OwnerScope.require(email);
        if(request==null||!"WITHDRAW".equals(request.confirmation())||!AuthInputPolicy.validExistingPassword(request.currentPassword()))throw rejected();
        User user=users.findById(owner.accountId()).filter(u->owner.matches(u)&&accounts.permits(u)).orElseThrow(HostedBetaAccountService::rejected);
        boolean matches=false;try{matches=passwords.matches(request.currentPassword(),user.getPassword());}catch(IllegalArgumentException ignored){}
        if(!matches)throw rejected();
        Query q=Query.query(Criteria.where("_id").is(owner.accountId()).and("email").is(owner.email()).and("authVersion").is(owner.authVersion()).and("isActive").is(true).and("betaPrivacyVersion").is(beta.privacyVersion()).and("deletionPending").ne(true));
        Update u=new Update().set("isActive",false).set("deletionPending",true).set("updatedAt",LocalDateTime.now()).inc("authVersion",1L);
        if(mongo.updateFirst(q,u,User.class).getModifiedCount()!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,"Account changed. Sign in and retry.");
        // Exact immutable incarnation + version already revokes all outstanding
        // tokens; best-effort cleanup is not a promise of physical erasure.
        try{mongo.remove(Query.query(Criteria.where("email").is(owner.email()).and("accountId").is(owner.accountId())),"account_tokens");}catch(RuntimeException ignored){}
    }
}

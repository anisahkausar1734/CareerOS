package com.careeros.careeros_backend.service;
import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.time.Duration;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
@Service
@RequiredArgsConstructor
public class AccountActionsService {
    private final UserRepository users;
    private final AccountTokenStore tokens;
    private final AccountCredentialStore credentials;
    private final AccountMailDelivery mail;
    private final PasswordEncoder encoder;
    private final LocalAccountPolicy policy;
    private final SecureRandom random=new SecureRandom();
    static final String VERIFY="VERIFY",RESET="RESET";
    public void requestVerification(String raw){request(raw,VERIFY);}
    public void requestReset(String raw){request(raw,RESET);}
    private void request(String raw,String purpose){
        String email=AccountAccess.normalize(raw);
        if(!AuthService.validEmail(email)||!policy.permitsMailValidationAddress(email))return;
        try{
            User user=users.findByEmail(email).orElse(null);
            if(!OwnerScope.supported(user)||!Boolean.TRUE.equals(user.getIsActive())||!mail.availableFor(email))return;
            boolean verified=Boolean.TRUE.equals(user.getIsEmailVerified());
            if((VERIFY.equals(purpose)&&verified)||(RESET.equals(purpose)&&!verified))return;
            byte[] bytes=new byte[32];random.nextBytes(bytes);
            String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            tokens.issue(email,user.getId(),purpose,AuthDigests.sha256(token),AccountCredentialStore.version(user),Instant.now().plus(VERIFY.equals(purpose)?Duration.ofMinutes(30):Duration.ofMinutes(15)));
            mail.send(email,purpose,token);
        }catch(RuntimeException ignored){
            // Public request response is identical on unavailable delivery and absent account.
            // Do not print token, address, delivery errors or provider payloads.
        }
    }
    public void verify(String token,String newPassword){finish(token,newPassword,VERIFY);}
    public void reset(String token,String newPassword){finish(token,newPassword,RESET);}
    private void finish(String token,String newPassword,String purpose){
        validatePassword(newPassword);
        if(token==null||!token.matches("[A-Za-z0-9_-]{43}"))throw invalid();
        var digest=AuthDigests.sha256(token);var now=Instant.now();
        var consumed=(policy.mailValidationRecipients().isEmpty()?tokens.consume(purpose,digest,now):tokens.consume(purpose,digest,now,policy.mailValidationRecipients())).orElseThrow(AccountActionsService::invalid);
        if(!policy.permitsMailValidationAddress(consumed.email()))throw invalid();
        User user=users.findByEmail(consumed.email()).orElseThrow(AccountActionsService::invalid);
        boolean verified=Boolean.TRUE.equals(user.getIsEmailVerified());
        if(!OwnerScope.supported(user)||user.getId()==null||!user.getId().equals(consumed.accountId())||!Boolean.TRUE.equals(user.getIsActive())||AccountCredentialStore.version(user)!=consumed.authVersion()||
           (VERIFY.equals(purpose)&&verified)||(RESET.equals(purpose)&&!verified))throw invalid();
        if(!credentials.replace(user.getId(),consumed.authVersion(),encoder.encode(newPassword),VERIFY.equals(purpose)))throw invalid();
    }
    public void change(String email,String current,String next){
        OwnerScope.Identity owner=OwnerScope.require(email);
        validatePassword(next);
        User user=users.findById(owner.accountId()).orElseThrow(AccountActionsService::invalid);
        if(!owner.matches(user)||!policy.permits(user)||current==null||current.getBytes(StandardCharsets.UTF_8).length>72||!matches(current,user.getPassword()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Password change was not completed.");
        if(!credentials.replace(owner.accountId(),owner.authVersion(),encoder.encode(next),false))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Account changed. Sign in and retry.");
    }
    private boolean matches(String raw,String hash){if(hash==null)return false;try{return encoder.matches(raw,hash);}catch(IllegalArgumentException ignored){return false;}}
    static void validatePassword(String password){
        if(password==null||password.length()<12||password.getBytes(StandardCharsets.UTF_8).length>72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a password of at least 12 characters (maximum 72 UTF-8 bytes).");
    }
    private static ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Code invalid, expired, already used, or account changed. Request a new code.");}
}

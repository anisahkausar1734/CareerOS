package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.*;
import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.AccountAccess;
import com.careeros.careeros_backend.security.LocalAccountPolicy;
import com.careeros.careeros_backend.security.OwnerScope;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String dummyHash;
    private final LocalAccountPolicy policy;
    private final AccountActionsService actions;
    public record LoginResult(AuthResponse response,long authVersion,String userId){}
    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, LocalAccountPolicy policy, AccountActionsService actions) {
        this.userRepository = userRepository; this.passwordEncoder = passwordEncoder;this.policy=policy;this.actions=actions;
        this.dummyHash = passwordEncoder.encode(java.util.UUID.randomUUID().toString());
    }
    public String testConnection() { return "Auth Service Working!"; }
    public AuthResponse signup(SignupRequest request) {
        String email = AccountAccess.normalize(request.getEmail());
        String fullName = request.getFullName() == null || request.getFullName().isBlank() ? "Student" : request.getFullName().trim();
        String password = request.getPassword();
        if(policy.mailValidationEnabled())fullName="Mail validation"; // do not persist a real display name in the inbox test
        if (fullName.length() > 100 || !validEmail(email) || password == null || password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid email and a password of at least 12 characters (maximum 72 UTF-8 bytes)");
        String hashed=passwordEncoder.encode(password);
        if(!policy.permitsMailValidationAddress(email))return signupResponse();
        if (userRepository.existsByEmail(email)) { actions.requestVerification(email);return signupResponse(); }
        User user = User.builder().fullName(fullName).email(email).password(hashed)
                .role("STUDENT").experienceLevel("Beginner").skills(new ArrayList<>()).interests(new ArrayList<>())
                .isActive(true).isEmailVerified(false).authVersion(0L).ownershipSchema(OwnerScope.CURRENT_SCHEMA).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build();
        try { userRepository.save(user); } catch (DuplicateKeyException e) { /* same response for existing accounts */ }
        actions.requestVerification(email);return signupResponse();
    }
    public LoginResult login(LoginRequest request) {
        String email = AccountAccess.normalize(request.getEmail());
        String password = request.getPassword();
        if (!validEmail(email) || password == null || password.getBytes(StandardCharsets.UTF_8).length > 72) throw invalidLogin();
        User user = policy.permitsMailValidationAddress(email)?userRepository.findByEmail(email).orElse(null):null;
        String stored = user == null || user.getPassword() == null ? dummyHash : user.getPassword();
        boolean matches = false;
        try { matches = passwordEncoder.matches(password, stored); } catch (IllegalArgumentException ignored) { /* generic failure */ }
        if (!OwnerScope.supported(user) || !matches || user.getId()==null || user.getId().isBlank() || !Boolean.TRUE.equals(user.getIsActive())||!policy.permits(user)) throw invalidLogin();
        return new LoginResult(response(user, "Login successful"),AccountCredentialStore.version(user),user.getId());
    }
    public AuthResponse me(String email) {
        OwnerScope.Identity owner=OwnerScope.require(email);
        User user = userRepository.findById(owner.accountId()).filter(u -> owner.matches(u)&&policy.permits(u)).orElseThrow(AuthService::invalidLogin);
        return response(user, "Signed in");
    }
    static boolean validEmail(String email) { return email.length() <= 254 && email.matches("^[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,63}$"); }
    private static AuthResponse signupResponse(){return AuthResponse.builder().success(true).role("STUDENT").message("If this account is eligible, a verification code can be delivered. Check your configured mailbox or request verification.").build();}
    private static ResponseStatusException invalidLogin() { return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials or email verification required"); }
    private AuthResponse response(User user, String message) { return AuthResponse.builder().success(true).message(message).email(user.getEmail()).fullName(user.getFullName()).role("STUDENT").emailVerified(Boolean.TRUE.equals(user.getIsEmailVerified())).localTestAccess(!Boolean.TRUE.equals(user.getIsEmailVerified())&&policy.isLocalTestAccount(user.getEmail())).mailValidation(policy.mailValidationEnabled()).build(); }
}

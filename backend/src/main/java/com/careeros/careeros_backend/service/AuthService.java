package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.*;
import com.careeros.careeros_backend.model.User;
import com.careeros.careeros_backend.repository.UserRepository;
import com.careeros.careeros_backend.security.AccountAccess;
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
    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository; this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode(java.util.UUID.randomUUID().toString());
    }
    public String testConnection() { return "Auth Service Working!"; }
    public AuthResponse signup(SignupRequest request) {
        String email = AccountAccess.normalize(request.getEmail());
        String fullName = request.getFullName() == null || request.getFullName().isBlank() ? "Student" : request.getFullName().trim();
        String password = request.getPassword();
        if (fullName.length() > 100 || !validEmail(email) || password == null || password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid email and a password of at least 12 characters (maximum 72 UTF-8 bytes)");
        if (userRepository.existsByEmail(email)) throw duplicate();
        User user = User.builder().fullName(fullName).email(email).password(passwordEncoder.encode(password))
                .role("STUDENT").experienceLevel("Beginner").skills(new ArrayList<>()).interests(new ArrayList<>())
                .isActive(true).isEmailVerified(false).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build();
        try { userRepository.save(user); } catch (DuplicateKeyException e) { throw duplicate(); }
        return response(user, "Account created. Sign in to continue.");
    }
    public AuthResponse login(LoginRequest request) {
        String email = AccountAccess.normalize(request.getEmail());
        String password = request.getPassword();
        if (!validEmail(email) || password == null || password.getBytes(StandardCharsets.UTF_8).length > 72) throw invalidLogin();
        User user = userRepository.findByEmail(email).orElse(null);
        String stored = user == null || user.getPassword() == null ? dummyHash : user.getPassword();
        boolean matches = false;
        try { matches = passwordEncoder.matches(password, stored); } catch (IllegalArgumentException ignored) { /* generic failure */ }
        if (user == null || !matches || !Boolean.TRUE.equals(user.getIsActive())) throw invalidLogin();
        return response(user, "Login successful");
    }
    public AuthResponse me(String email) {
        User user = userRepository.findByEmail(email).filter(u -> Boolean.TRUE.equals(u.getIsActive())).orElseThrow(AuthService::invalidLogin);
        return response(user, "Signed in");
    }
    private static boolean validEmail(String email) { return email.length() <= 254 && email.matches("^[a-z0-9._+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,63}$"); }
    private static ResponseStatusException duplicate() { return new ResponseStatusException(HttpStatus.CONFLICT, "Unable to create an account with these details"); }
    private static ResponseStatusException invalidLogin() { return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"); }
    private static AuthResponse response(User user, String message) { return AuthResponse.builder().success(true).message(message).email(user.getEmail()).fullName(user.getFullName()).role("STUDENT").build(); }
}

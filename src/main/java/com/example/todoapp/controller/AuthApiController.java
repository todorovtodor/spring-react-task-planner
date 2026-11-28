package com.example.todoapp.controller;

import com.example.todoapp.dto.LoginRequest;
import com.example.todoapp.dto.RegisterRequest;
import com.example.todoapp.model.User;
import com.example.todoapp.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthApiController {

    private static final Logger logger = LoggerFactory.getLogger(AuthApiController.class);
    private static final int MIN_PASSWORD_LENGTH = 6;

    private final UserService userService;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

    public AuthApiController(UserService userService, AuthenticationManager authenticationManager) {
        this.userService = userService;
        this.authenticationManager = authenticationManager;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        try {
            User user = userService.register(request.getUsername(), request.getPassword(), request.getEmail());
            Map<String, Object> body = userBody(user);
            body.put("message", "Registration successful");
            return ResponseEntity.status(HttpStatus.CREATED).body(body);
        } catch (IllegalArgumentException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            logger.error("Registration failed", e);
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "Registration failed");
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request,
                                   HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        try {
            User user = userService.findByEmail(request.getEmail())
                    .orElseThrow(() -> new IllegalArgumentException("Unknown e-mail"));
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(user.getUsername(), request.getPassword()));

            // new session id after login (session fixation protection), then persist the login in the session
            if (httpRequest.getSession(false) != null) {
                httpRequest.changeSessionId();
            }
            storeInSession(authentication, httpRequest, httpResponse);

            Map<String, Object> body = userBody(user);
            body.put("message", "Login successful");
            return ResponseEntity.ok(body);
        } catch (IllegalArgumentException | AuthenticationException e) {
            // same answer for unknown e-mail and wrong password: do not reveal which accounts exist
            logger.info("Failed login attempt");
            return error(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
    }

    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(Principal principal) {
        return ResponseEntity.ok(userBody(userService.getByUsername(principal.getName())));
    }

    @PutMapping("/profile")
    public ResponseEntity<?> updateProfile(@RequestBody Map<String, String> request,
                                           Authentication authentication,
                                           HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        User user = userService.getByUsername(authentication.getName());

        String newUsername = request.get("username");
        String newEmail = request.get("email");
        boolean usernameChanged = newUsername != null && !newUsername.equals(user.getUsername());
        boolean emailChanged = newEmail != null && !newEmail.equals(user.getEmail());

        if (usernameChanged && (newUsername.length() < 3 || newUsername.length() > 50)) {
            return error(HttpStatus.BAD_REQUEST, "Username must be between 3 and 50 characters");
        }
        if (emailChanged && !newEmail.matches("^[^@\\s]+@[^@\\s]+$")) {
            return error(HttpStatus.BAD_REQUEST, "Email must be valid");
        }
        if (usernameChanged && userService.findByUsername(newUsername).isPresent()) {
            return error(HttpStatus.CONFLICT, "Username already exists");
        }
        if (emailChanged && userService.findByEmail(newEmail).isPresent()) {
            return error(HttpStatus.CONFLICT, "Email already registered");
        }

        if (usernameChanged) user.setUsername(newUsername);
        if (emailChanged) user.setEmail(newEmail);
        userService.save(user);

        if (usernameChanged) {
            // the session identifies the user by username, so re-issue it under the new name
            storeInSession(new UsernamePasswordAuthenticationToken(
                    user.getUsername(), null, authentication.getAuthorities()), httpRequest, httpResponse);
        }

        Map<String, Object> body = userBody(user);
        body.put("message", "Profile updated successfully");
        return ResponseEntity.ok(body);
    }

    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(@RequestBody Map<String, String> request, Principal principal) {
        User user = userService.getByUsername(principal.getName());
        String oldPassword = request.get("oldPassword");
        String newPassword = request.get("newPassword");

        if (oldPassword == null || !userService.verifyPassword(user, oldPassword)) {
            return error(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        if (newPassword == null || newPassword.length() < MIN_PASSWORD_LENGTH) {
            return error(HttpStatus.BAD_REQUEST, "Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        userService.updatePassword(user, newPassword);
        return ResponseEntity.ok(Map.of("message", "Password changed successfully"));
    }

    private void storeInSession(Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }

    private Map<String, Object> userBody(User user) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", user.getId());
        body.put("username", user.getUsername());
        body.put("email", user.getEmail());
        body.put("authProvider", user.getAuthProvider().name());
        body.put("createdDate", user.getCreatedDate());
        return body;
    }

    private ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("message", message));
    }
}

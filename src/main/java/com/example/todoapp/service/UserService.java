package com.example.todoapp.service;

import com.example.todoapp.model.Role;
import com.example.todoapp.model.Theme;
import com.example.todoapp.model.User;
import com.example.todoapp.repository.UserRepository;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.Set;

@Service
public class UserService {
    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;

    public UserService(UserRepository userRepo,
                       PasswordEncoder passwordEncoder,
                       Optional<JavaMailSender> mailSender) {
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender.orElse(null);
    }

    /**
     * Registers a new user, assigns default ROLE_USER and LIGHT theme,
     * then sends a welcome email.
     */
    public User register(String username, String rawPassword, String email) {
        if (userRepo.findByUsername(username).isPresent()) {
            throw new IllegalArgumentException("Username already exists: " + username);
        }
        User u = new User();
        u.setUsername(username);
        u.setPassword(passwordEncoder.encode(rawPassword));
        u.setEmail(email);
        u.setRoles(Set.of(Role.USER));
        u.setTheme(Theme.LIGHT);
        User saved = userRepo.save(u);
        // send welcome email
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setTo(saved.getEmail());
        //Betreff
        msg.setSubject("Welcome to To-Do App!");
        msg.setText(
                "Hello, " + saved.getUsername() + "!\n\n" +
                        "Thank you for registering in our application.\n" +
                        "Start adding tasks and I'll help you remember every one!"
        );
        if (mailSender != null) {
            try {
                mailSender.send(msg);
            } catch (Exception e) {
                // Log but don't fail if email sending fails
                System.err.println("Failed to send welcome email: " + e.getMessage());
            }
        }

        return saved;
    }

    /**
     * Updates user's email and password.
     */
    public User updateProfile(Long userId, String newEmail, String newRawPassword) {
        User u = userRepo.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found with ID: " + userId));
        u.setEmail(newEmail);
        if (newRawPassword != null && !newRawPassword.isBlank()) {
            u.setPassword(passwordEncoder.encode(newRawPassword));
        }
        return userRepo.save(u);
    }

    /**
     * Updates user's selected theme.
     */
    public User updateTheme(Long userId, Theme theme) {
        User u = userRepo.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found with ID: " + userId));
        u.setTheme(theme);
        return userRepo.save(u);
    }

    /**
     * Finds a user by username.
     */
    public Optional<User> findByUsername(String username) {
        return userRepo.findByUsername(username);
    }

    /**
     * Finds a user by email.
     */
    public Optional<User> findByEmail(String email) {
        return userRepo.findByEmail(email);
    }

    /**
     * Verifies if the provided password matches the user's password.
     */
    public boolean verifyPassword(User user, String rawPassword) {
        return passwordEncoder.matches(rawPassword, user.getPassword());
    }

    /**
     * Updates a user's password.
     */
    public void updatePassword(User user, String newRawPassword) {
        user.setPassword(passwordEncoder.encode(newRawPassword));
        userRepo.save(user);
    }

    /**
     * Saves a user.
     */
    public void save(User user) {
        userRepo.save(user);
    }
}

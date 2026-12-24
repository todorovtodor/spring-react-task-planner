package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.model.Role;
import io.github.todorovtodor.taskplanner.model.Theme;
import io.github.todorovtodor.taskplanner.model.User;
import io.github.todorovtodor.taskplanner.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.Set;

@Service
public class UserService {
    private static final Logger logger = LoggerFactory.getLogger(UserService.class);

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

    public User register(String username, String rawPassword, String email) {
        if (userRepo.findByUsername(username).isPresent()) {
            throw new IllegalArgumentException("Username already exists: " + username);
        }
        if (userRepo.findByEmailIgnoreCase(email).isPresent()) {
            throw new IllegalArgumentException("Email already registered: " + email);
        }
        User u = new User();
        u.setUsername(username);
        u.setPassword(passwordEncoder.encode(rawPassword));
        u.setEmail(email);
        u.setRoles(Set.of(Role.USER));
        u.setTheme(Theme.LIGHT);
        User saved = userRepo.save(u);
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setTo(saved.getEmail());
        msg.setSubject("Welcome to Task Planner!");
        msg.setText(
                "Hello, " + saved.getUsername() + "!\n\n" +
                        "Thank you for registering in our application.\n" +
                        "Start adding tasks and I'll help you remember every one!"
        );
        if (mailSender != null) {
            try {
                mailSender.send(msg);
            } catch (Exception e) {
                logger.warn("Failed to send welcome email: {}", e.getMessage());
            }
        }

        return saved;
    }

    /** For the logged-in user: a session whose user no longer exists is treated as unauthenticated (401). */
    public User getByUsername(String username) {
        return userRepo.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
    }

    public Optional<User> findByUsername(String username) {
        return userRepo.findByUsername(username);
    }

    public Optional<User> findByEmail(String email) {
        return userRepo.findByEmailIgnoreCase(email);
    }

    public boolean verifyPassword(User user, String rawPassword) {
        return passwordEncoder.matches(rawPassword, user.getPassword());
    }

    public void updatePassword(User user, String newRawPassword) {
        user.setPassword(passwordEncoder.encode(newRawPassword));
        userRepo.save(user);
    }

    public void save(User user) {
        userRepo.save(user);
    }
}

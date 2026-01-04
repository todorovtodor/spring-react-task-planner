package com.example.todoapp.service;

import com.example.todoapp.model.AuthProvider;
import com.example.todoapp.model.Role;
import com.example.todoapp.model.Theme;
import com.example.todoapp.model.User;
import com.example.todoapp.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;

@Service
public class OAuth2UserService {
    private static final Logger logger = LoggerFactory.getLogger(OAuth2UserService.class);
    private final UserRepository userRepository;

    public OAuth2UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * Processes OAuth2 user login. Creates a new user or updates existing one.
     */
    public User processOAuth2User(String provider, OAuth2User oAuth2User) {
        logger.info("Processing OAuth2 user for provider: {}", provider);
        Map<String, Object> attributes = oAuth2User.getAttributes();
        logger.debug("OAuth2 attributes: {}", attributes.keySet());
        
        String email = null;
        String name = null;
        String providerId = null;

        if ("facebook".equalsIgnoreCase(provider)) {
            providerId = (String) attributes.get("id");
            email = (String) attributes.get("email");
            name = (String) attributes.get("name");
        } else if ("google".equalsIgnoreCase(provider)) {
            providerId = (String) attributes.get("sub");
            email = (String) attributes.get("email");
            name = (String) attributes.get("name");
            logger.info("Google OAuth2 - email: {}, providerId: {}", email, providerId);
        }

        if (email == null || email.isEmpty()) {
            logger.error("Email not available from provider: {}", provider);
            throw new IllegalArgumentException("Email not available from " + provider);
        }

        // Check if user already exists by email
        var existingUser = userRepository.findByEmail(email);
        if (existingUser.isPresent()) {
            logger.info("User already exists with email: {}", email);
            User user = existingUser.get();
            // Update provider info if needed
            if (user.getProviderId() == null) {
                user.setProviderId(providerId);
                user.setAuthProvider(AuthProvider.valueOf(provider.toUpperCase()));
                user = userRepository.save(user);
                logger.info("Updated existing user with OAuth2 provider info");
            }
            return user;
        }

        // Check if user exists by provider and providerId
        var userByProvider = userRepository.findByAuthProviderAndProviderId(
                AuthProvider.valueOf(provider.toUpperCase()),
                providerId
        );
        if (userByProvider.isPresent()) {
            logger.info("User found by provider and providerId");
            return userByProvider.get();
        }

        // Create new user
        logger.info("Creating new user with email: {}", email);
        User newUser = new User();
        newUser.setEmail(email);

        // Generate unique username - omit provider suffix for google so usernames don't end with _google
        String rawLocal = email.split("@")[0];
        String baseUsername = rawLocal;
        if (!"google".equalsIgnoreCase(provider)) {
            baseUsername = rawLocal + "_" + provider;
        }
        String username = baseUsername;
        int counter = 1;
        while (userRepository.findByUsername(username).isPresent()) {
            username = baseUsername + "_" + counter;
            counter++;
        }
        newUser.setUsername(username);
        
        newUser.setAuthProvider(AuthProvider.valueOf(provider.toUpperCase()));
        newUser.setProviderId(providerId);
        newUser.setRoles(Set.of(Role.USER));
        newUser.setTheme(Theme.LIGHT);
        // No password for OAuth2 users
        newUser.setPassword(null);

        User savedUser = userRepository.save(newUser);
        logger.info("New OAuth2 user created with username: {}", username);
        return savedUser;
    }
}

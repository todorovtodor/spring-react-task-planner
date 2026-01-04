package com.example.todoapp.config;

import com.example.todoapp.model.Role;
import com.example.todoapp.service.OAuth2UserService;
import com.example.todoapp.model.User;
import com.example.todoapp.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

@Service
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    private static final Logger logger = LoggerFactory.getLogger(CustomOAuth2UserService.class);
    private final OAuth2UserService oAuth2UserService;
    private final UserRepository userRepository;

    public CustomOAuth2UserService(OAuth2UserService oAuth2UserService, UserRepository userRepository) {
        this.oAuth2UserService = oAuth2UserService;
        this.userRepository = userRepository;
    }

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        try {
            logger.info("Loading OAuth2 user for: {}", userRequest.getClientRegistration().getRegistrationId());
        OAuth2User oAuth2User = super.loadUser(userRequest);
            logger.info("OAuth2User loaded, attributes: {}", oAuth2User.getAttributes().keySet());
        
        String registrationId = userRequest.getClientRegistration().getRegistrationId();
        User user = oAuth2UserService.processOAuth2User(registrationId, oAuth2User);
        // Persist access token (refresh token not available on OAuth2UserRequest)
        var accessToken = userRequest.getAccessToken();
        if (accessToken != null) {
            user.setProviderAccessToken(accessToken.getTokenValue());
            user.setProviderTokenExpiry(accessToken.getExpiresAt());
            userRepository.save(user);
        }
            logger.info("User processed successfully, id: {}, username: {}", user.getId(), user.getUsername());

        // Convert user roles to authorities
        Collection<GrantedAuthority> authorities = new HashSet<>();
        for (Role role : user.getRoles()) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + role.name()));
        }

        // Create a mutable copy of attributes and add the application username so
        // the OAuth2 principal name (auth.getName()) resolves to our User.username
        var attrs = new java.util.HashMap<String, Object>(oAuth2User.getAttributes());
        attrs.put("app_username", user.getUsername());

        // Use the injected app attribute as the principal name
        String principalAttr = "app_username";
        logger.info("Creating DefaultOAuth2User with principal attribute: {}", principalAttr);
        return new DefaultOAuth2User(authorities, attrs, principalAttr);
        } catch (Exception e) {
            logger.error("Error during OAuth2 user loading", e);
            OAuth2Error error = new OAuth2Error("server_error", "Authentication failed: " + e.getMessage(), null);
            throw new OAuth2AuthenticationException(error, e);
        }
    }
}

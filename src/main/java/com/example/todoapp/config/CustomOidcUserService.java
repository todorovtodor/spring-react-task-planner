package com.example.todoapp.config;

import com.example.todoapp.model.Role;
import com.example.todoapp.model.User;
import com.example.todoapp.service.OAuth2UserService;
import com.example.todoapp.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Service
public class CustomOidcUserService extends OidcUserService {

    private static final Logger logger = LoggerFactory.getLogger(CustomOidcUserService.class);
    private final OAuth2UserService oAuth2UserService;
    private final UserRepository userRepository;

    public CustomOidcUserService(OAuth2UserService oAuth2UserService, UserRepository userRepository) {
        this.oAuth2UserService = oAuth2UserService;
        this.userRepository = userRepository;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        OidcUser oidcUser = super.loadUser(userRequest);
        try {
            String registrationId = userRequest.getClientRegistration().getRegistrationId();
            User user = oAuth2UserService.processOAuth2User(registrationId, oidcUser);
            // Persist access token (refresh token not available on OAuth2UserRequest)
            var accessToken = userRequest.getAccessToken();
            if (accessToken != null) {
                user.setProviderAccessToken(accessToken.getTokenValue());
                user.setProviderTokenExpiry(accessToken.getExpiresAt());
                userRepository.save(user);
            }
            logger.info("OIDC user processed, app username={}", user.getUsername());

            // Convert roles
            Collection<GrantedAuthority> authorities = new HashSet<>();
            for (Role role : user.getRoles()) {
                authorities.add(new SimpleGrantedAuthority("ROLE_" + role.name()));
            }

            // Merge claims and ensure app_username is present so the principal name resolves to our app username
            Map<String, Object> claims = new HashMap<>(oidcUser.getClaims());
            claims.put("app_username", user.getUsername());

            // Always provide an OidcUserInfo built from the merged claims so DefaultOidcUser sees the attribute
            OidcUserInfo userInfo = new OidcUserInfo(claims);

            // Build a DefaultOidcUser with name attribute 'app_username'
            OidcIdToken idToken = oidcUser.getIdToken();
            return new DefaultOidcUser(authorities, idToken, userInfo, "app_username");
        } catch (Exception e) {
            logger.error("Error processing OIDC user", e);
            throw e;
        }
    }
}

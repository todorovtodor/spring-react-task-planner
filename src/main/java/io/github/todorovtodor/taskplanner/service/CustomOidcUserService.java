package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.model.User;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Maps a Google login to a local user and makes the local username the principal name. */
@Service
public class CustomOidcUserService extends OidcUserService {

    private final OAuth2UserService oAuth2UserService;

    public CustomOidcUserService(OAuth2UserService oAuth2UserService) {
        this.oAuth2UserService = oAuth2UserService;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) {
        OidcUser oidcUser = super.loadUser(userRequest);
        User user = oAuth2UserService.processOAuth2User(
                userRequest.getClientRegistration().getRegistrationId(), oidcUser);

        Map<String, Object> claims = new HashMap<>(oidcUser.getClaims());
        claims.put("app_username", user.getUsername());
        return new DefaultOidcUser(
                user.getRoles().stream()
                        .map(role -> new SimpleGrantedAuthority("ROLE_" + role.name()))
                        .collect(Collectors.toSet()),
                oidcUser.getIdToken(), new OidcUserInfo(claims), "app_username");
    }
}

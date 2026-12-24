package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.model.AuthProvider;
import io.github.todorovtodor.taskplanner.model.Role;
import io.github.todorovtodor.taskplanner.model.User;
import io.github.todorovtodor.taskplanner.repository.UserRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.Set;

/** Decides which local account an external identity belongs to. */
@Service
public class OAuth2UserService {

    public static final String ACCOUNT_EXISTS = "account_exists";

    private final UserRepository users;

    public OAuth2UserService(UserRepository users) {
        this.users = users;
    }

    /**
     * The provider's id is the identity; the e-mail alone never opens an existing account. Local e-mails are not
     * verified, so somebody could register a victim's address and wait for them to arrive through Google.
     * An existing account is linked only from inside its own session.
     */
    public User processOAuth2User(String provider, OAuth2User identity) {
        String providerId = identity.getAttribute("sub");
        String email = identity.getAttribute("email");
        if (email == null || email.isBlank()) {
            throw new OAuth2AuthenticationException(new OAuth2Error("missing_email"), "Email not available from " + provider);
        }

        Optional<User> known = users.findByProviderId(providerId);
        if (known.isPresent()) {
            return known.get();
        }

        Optional<User> loggedIn = loggedInUser().filter(user -> user.getProviderId() == null);
        if (loggedIn.isPresent()) {
            User user = loggedIn.get();
            user.setProviderId(providerId);
            return users.save(user);
        }

        if (users.findByEmailIgnoreCase(email).isPresent()) {
            throw new OAuth2AuthenticationException(new OAuth2Error(ACCOUNT_EXISTS), "E-mail belongs to another account");
        }

        User user = new User();
        user.setEmail(email);
        user.setUsername(freeUsername(email.split("@")[0]));
        user.setAuthProvider(AuthProvider.valueOf(provider.toUpperCase()));
        user.setProviderId(providerId);
        user.setRoles(Set.of(Role.USER));
        return users.save(user);
    }

    private Optional<User> loggedInUser() {
        Authentication current = SecurityContextHolder.getContext().getAuthentication();
        if (current == null || current instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }
        return users.findByUsername(current.getName());
    }

    private String freeUsername(String base) {
        String username = base;
        for (int i = 1; users.findByUsername(username).isPresent(); i++) {
            username = base + "_" + i;
        }
        return username;
    }
}

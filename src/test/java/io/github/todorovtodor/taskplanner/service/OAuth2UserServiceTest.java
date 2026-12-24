package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.model.AuthProvider;
import io.github.todorovtodor.taskplanner.model.Role;
import io.github.todorovtodor.taskplanner.model.User;
import io.github.todorovtodor.taskplanner.repository.TaskRepository;
import io.github.todorovtodor.taskplanner.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.test.context.ActiveProfiles;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Which local account a Google identity ends up in, against the real database. */
@SpringBootTest
@ActiveProfiles("test")
class OAuth2UserServiceTest {

    @Autowired OAuth2UserService service;
    @Autowired UserRepository users;
    @Autowired TaskRepository tasks;

    @BeforeEach
    void clean() {
        tasks.deleteAll();
        users.deleteAll();
    }

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void firstGoogleLoginCreatesAUserWithoutPassword() {
        User created = service.processOAuth2User("google", google("sub-1", "test@gmail.com"));

        assertThat(created.getUsername()).isEqualTo("test");
        assertThat(created.getAuthProvider()).isEqualTo(AuthProvider.GOOGLE);
        assertThat(created.getProviderId()).isEqualTo("sub-1");
        assertThat(created.getRoles()).containsExactly(Role.USER);
        assertThat(created.getPassword()).isNull();
    }

    @Test
    void takenUsernameGetsASuffix() {
        localUser("test", "someone@example.com");

        assertThat(service.processOAuth2User("google", google("sub-1", "test@gmail.com")).getUsername())
                .isEqualTo("test_1");
    }

    @Test
    void returningGoogleUserIsRecognisedByIdEvenAfterChangingTheEmail() {
        User first = service.processOAuth2User("google", google("sub-1", "test@gmail.com"));
        first.setEmail("changed@example.com");
        users.save(first);

        assertThat(service.processOAuth2User("google", google("sub-1", "test@gmail.com")).getId())
                .isEqualTo(first.getId());
    }

    /** Local e-mails are not verified, so whoever registered this one may not own it. */
    @Test
    void googleLoginDoesNotTakeOverALocalAccountWithTheSameEmail() {
        User squatter = localUser("attacker", "victim@gmail.com");

        assertRefused(google("sub-victim", "Victim@gmail.com"));
        assertThat(users.findById(squatter.getId()).orElseThrow().getProviderId()).isNull();
    }

    @Test
    void googleLoginDoesNotEnterAnotherGoogleUsersAccountWithTheSameEmail() {
        User attacker = service.processOAuth2User("google", google("sub-attacker", "attacker@gmail.com"));
        attacker.setEmail("victim@gmail.com");
        users.save(attacker);

        assertRefused(google("sub-victim", "victim@gmail.com"));
    }

    @Test
    void loggedInLocalUserCanConnectGoogle() {
        User local = localUser("alice", "alice@gmail.com");
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("alice", null, "ROLE_USER"));

        User linked = service.processOAuth2User("google", google("sub-alice", "alice@gmail.com"));

        assertThat(linked.getId()).isEqualTo(local.getId());
        assertThat(linked.getProviderId()).isEqualTo("sub-alice");
    }

    @Test
    void missingEmailIsRejected() {
        assertThatThrownBy(() -> service.processOAuth2User("google", google("sub-1", null)))
                .hasMessageContaining("Email not available from google");
    }

    private void assertRefused(OAuth2User identity) {
        assertThatThrownBy(() -> service.processOAuth2User("google", identity))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class,
                        e -> assertThat(e.getError().getErrorCode()).isEqualTo("account_exists"));
    }

    private User localUser(String username, String email) {
        User u = new User();
        u.setUsername(username);
        u.setEmail(email);
        u.setPassword("hash");
        u.setRoles(Set.of(Role.USER));
        return users.save(u);
    }

    private static OAuth2User google(String sub, String email) {
        Map<String, Object> attributes = new HashMap<>(Map.of("sub", sub, "name", "Test"));
        attributes.put("email", email);
        return new DefaultOAuth2User(Set.of(), attributes, "sub");
    }
}

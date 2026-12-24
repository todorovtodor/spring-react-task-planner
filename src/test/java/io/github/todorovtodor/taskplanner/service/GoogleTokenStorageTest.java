package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.model.Role;
import io.github.todorovtodor.taskplanner.model.User;
import io.github.todorovtodor.taskplanner.repository.TaskRepository;
import io.github.todorovtodor.taskplanner.repository.UserRepository;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Google tokens in the real database, refreshed against a local stand-in for Google's token endpoint. */
@SpringBootTest
@ActiveProfiles("test")
class GoogleTokenStorageTest {

    private static final HttpServer TOKEN_ENDPOINT = startTokenEndpoint();

    @DynamicPropertySource
    static void googleTokenUri(DynamicPropertyRegistry registry) {
        registry.add("spring.security.oauth2.client.provider.google.token-uri",
                () -> "http://localhost:" + TOKEN_ENDPOINT.getAddress().getPort() + "/token");
    }

    @AfterAll
    static void stopTokenEndpoint() {
        TOKEN_ENDPOINT.stop(0);
    }

    @Autowired OAuth2AuthorizedClientManager tokens;
    @Autowired OAuth2AuthorizedClientService storage;
    @Autowired ClientRegistrationRepository registrations;
    @Autowired UserRepository users;
    @Autowired TaskRepository tasks;

    private User alice;

    @BeforeEach
    void aliceLoggedInWithGoogleTwoHoursAgo() {
        tasks.deleteAll();
        users.deleteAll();
        alice = new User();
        alice.setUsername("alice");
        alice.setEmail("alice@example.com");
        alice.setRoles(Set.of(Role.USER));
        alice = users.save(alice);

        Instant login = Instant.now().minusSeconds(7200);
        storage.saveAuthorizedClient(new OAuth2AuthorizedClient(registrations.findByRegistrationId("google"), "alice",
                new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "expired-token", login, login.plusSeconds(3600)),
                new OAuth2RefreshToken("refresh-token", login)), new TestingAuthenticationToken("alice", null));
    }

    @Test
    void expiredTokenIsRefreshedAndStored() {
        assertThat(tokenOf("alice")).isEqualTo("fresh-token");
        assertThat(storage.loadAuthorizedClient("google", "alice").getAccessToken().getTokenValue())
                .isEqualTo("fresh-token");
    }

    @Test
    void renamingAUserKeepsTheirTokensAndLeavesNoneForTheNextOwnerOfTheName() {
        alice.setUsername("alicia");
        users.save(alice);

        assertThat(tokenOf("alicia")).isEqualTo("fresh-token");
        assertThat(tokenOf("alice")).isNull();
    }

    private String tokenOf(String username) {
        OAuth2AuthorizedClient client = tokens.authorize(
                OAuth2AuthorizeRequest.withClientRegistrationId("google").principal(username).build());
        return client == null ? null : client.getAccessToken().getTokenValue();
    }

    private static HttpServer startTokenEndpoint() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext("/token", exchange -> {
                String form = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                boolean valid = form.contains("grant_type=refresh_token") && form.contains("refresh_token=refresh-token");
                byte[] body = (valid
                        ? "{\"access_token\":\"fresh-token\",\"token_type\":\"Bearer\",\"expires_in\":3600}"
                        : "{\"error\":\"invalid_grant\"}").getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(valid ? 200 : 400, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}

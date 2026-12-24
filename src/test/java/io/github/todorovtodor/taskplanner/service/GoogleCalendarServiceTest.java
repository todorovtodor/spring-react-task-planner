package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.model.Task;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GoogleCalendarServiceTest {

    private static final String EVENTS = "https://www.googleapis.com/calendar/v3/calendars/primary/events";

    private MockRestServiceServer google;
    private GoogleCalendarService service;
    private OAuth2AuthorizedClient authorizedClient = clientWithToken("token-123");
    private Task task;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        google = MockRestServiceServer.bindTo(builder).build();
        OAuth2AuthorizedClientManager tokens = request -> authorizedClient;
        service = new GoogleCalendarService(builder, tokens);

        task = new Task();
        task.setTitle("Dentist");
        task.setCalendarEventId("abc123");
        task.setStartTime(LocalDateTime.of(2030, 1, 1, 10, 0));
        task.setEndTime(LocalDateTime.of(2030, 1, 1, 11, 0));
        task.setTimeZone("Europe/Sofia");
    }

    @Test
    void savingReplacesTheEvent() {
        google.expect(requestTo(EVENTS + "/abc123")).andExpect(method(HttpMethod.PUT))
                .andExpect(header("Authorization", "Bearer token-123"))
                .andExpect(jsonPath("$.summary").value("Dentist"))
                .andExpect(jsonPath("$.start.dateTime").value("2030-01-01T10:00:00"))
                .andExpect(jsonPath("$.start.timeZone").value("Europe/Sofia"))
                .andExpect(jsonPath("$.end.dateTime").value("2030-01-01T11:00:00"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        service.saveEvent("alice", task);

        google.verify();
    }

    /** With an id chosen by us a repeated create can't make a second event. */
    @Test
    void savingCreatesAMissingEventUnderTheIdOfTheTask() {
        google.expect(requestTo(EVENTS + "/abc123")).andExpect(method(HttpMethod.PUT))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        google.expect(requestTo(EVENTS)).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer token-123"))
                .andExpect(jsonPath("$.id").value("abc123"))
                .andExpect(jsonPath("$.summary").value("Dentist"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        service.saveEvent("alice", task);

        google.verify();
    }

    /** Google rejects events without an end. */
    @Test
    void aTaskWithoutEndTimeBecomesAOneHourEvent() {
        task.setEndTime(null);
        google.expect(requestTo(EVENTS + "/abc123")).andExpect(jsonPath("$.end.dateTime").value("2030-01-01T11:00:00"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        service.saveEvent("alice", task);

        google.verify();
    }

    @Test
    void deletingAnEventThatIsAlreadyGoneSucceeds() {
        google.expect(requestTo(EVENTS + "/abc123")).andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(HttpStatus.GONE));

        service.deleteEvent("alice", "abc123");

        google.verify();
    }

    @Test
    void otherGoogleErrorsReachTheCaller() {
        google.expect(requestTo(EVENTS + "/abc123")).andRespond(withServerError());

        assertThatThrownBy(() -> service.saveEvent("alice", task)).isInstanceOf(HttpServerErrorException.class);
    }

    @Test
    void usersWithoutGoogleLoginAreSkipped() {
        authorizedClient = null;

        // the mock server fails on any request
        service.saveEvent("alice", task);
        service.deleteEvent("alice", "abc123");
    }

    private static OAuth2AuthorizedClient clientWithToken(String token) {
        ClientRegistration registration = ClientRegistration.withRegistrationId("google")
                .clientId("cid")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizationUri("https://example.com/auth")
                .tokenUri("https://example.com/token")
                .redirectUri("https://example.com/redirect")
                .build();
        return new OAuth2AuthorizedClient(registration, "alice", new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER, token, Instant.now(), Instant.now().plusSeconds(3600)));
    }
}

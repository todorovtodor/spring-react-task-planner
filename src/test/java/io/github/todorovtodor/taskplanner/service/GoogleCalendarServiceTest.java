package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.model.Task;
import io.github.todorovtodor.taskplanner.model.User;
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

import static org.assertj.core.api.Assertions.assertThat;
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
    private User user;
    private Task task;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        google = MockRestServiceServer.bindTo(builder).build();
        OAuth2AuthorizedClientManager tokens = request -> authorizedClient;
        service = new GoogleCalendarService(builder, tokens);

        user = new User();
        user.setUsername("alice");
        task = new Task();
        task.setTitle("Dentist");
        task.setStartTime(LocalDateTime.of(2030, 1, 1, 10, 0));
        task.setEndTime(LocalDateTime.of(2030, 1, 1, 11, 0));
        task.setTimeZone("Europe/Sofia");
    }

    @Test
    void createSendsTheTaskAndRemembersTheEventId() {
        google.expect(requestTo(EVENTS)).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer token-123"))
                .andExpect(jsonPath("$.summary").value("Dentist"))
                .andExpect(jsonPath("$.start.dateTime").value("2030-01-01T10:00:00"))
                .andExpect(jsonPath("$.start.timeZone").value("Europe/Sofia"))
                .andExpect(jsonPath("$.end.dateTime").value("2030-01-01T11:00:00"))
                .andRespond(withSuccess("{\"id\":\"event-1\",\"status\":\"confirmed\"}", MediaType.APPLICATION_JSON));

        service.createEventForTask(user, task);

        google.verify();
        assertThat(task.getCalendarEventId()).isEqualTo("event-1");
    }

    /** Google rejects events without an end. */
    @Test
    void aTaskWithoutEndTimeBecomesAOneHourEvent() {
        task.setEndTime(null);
        google.expect(requestTo(EVENTS)).andExpect(jsonPath("$.end.dateTime").value("2030-01-01T11:00:00"))
                .andRespond(withSuccess("{\"id\":\"event-1\"}", MediaType.APPLICATION_JSON));

        service.createEventForTask(user, task);

        google.verify();
    }

    @Test
    void updateReplacesTheExistingEvent() {
        task.setCalendarEventId("event-1");
        google.expect(requestTo(EVENTS + "/event-1")).andExpect(method(HttpMethod.PUT))
                .andExpect(header("Authorization", "Bearer token-123"))
                .andExpect(jsonPath("$.summary").value("Dentist"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        service.updateEventForTask(user, task);

        google.verify();
    }

    @Test
    void deletingAnEventThatIsAlreadyGoneSucceeds() {
        task.setCalendarEventId("event-1");
        google.expect(requestTo(EVENTS + "/event-1")).andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(HttpStatus.GONE));

        service.deleteEventForTask(user, task);

        google.verify();
    }

    @Test
    void otherGoogleErrorsReachTheCaller() {
        google.expect(requestTo(EVENTS)).andRespond(withServerError());

        assertThatThrownBy(() -> service.createEventForTask(user, task)).isInstanceOf(HttpServerErrorException.class);
    }

    @Test
    void usersWithoutGoogleLoginAreSkipped() {
        authorizedClient = null;

        service.createEventForTask(user, task);

        assertThat(task.getCalendarEventId()).isNull();
    }

    @Test
    void tasksWithoutStartTimeAreSkipped() {
        task.setStartTime(null);

        service.createEventForTask(user, task);

        assertThat(task.getCalendarEventId()).isNull();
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

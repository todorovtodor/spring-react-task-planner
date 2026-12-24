package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.model.Task;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Mirrors tasks as events in the user's primary Google Calendar. Users without a Google login are skipped.
 * Failures are thrown to the caller, {@link CalendarOutbox}, which repeats the call later.
 */
@Service
public class GoogleCalendarService {

    private static final String EVENTS_URL = "https://www.googleapis.com/calendar/v3/calendars/primary/events";

    private final RestClient restClient;
    private final OAuth2AuthorizedClientManager authorizedClients;

    public GoogleCalendarService(RestClient.Builder restClientBuilder, OAuth2AuthorizedClientManager authorizedClients) {
        this.restClient = restClientBuilder.build();
        this.authorizedClients = authorizedClients;
    }

    /** Replaces the event of this task, or creates it when Google does not have it yet. */
    public void saveEvent(String username, Task task) {
        accessToken(username).ifPresent(token -> {
            Map<String, Object> event = eventBody(task);
            try {
                send(HttpMethod.PUT, token, event, EVENTS_URL + "/{id}", task.getCalendarEventId());
            } catch (HttpClientErrorException.NotFound notCreatedYet) {
                send(HttpMethod.POST, token, event, EVENTS_URL);
            }
        });
    }

    /** An event that is already gone counts as deleted. */
    public void deleteEvent(String username, String eventId) {
        accessToken(username).ifPresent(token -> {
            try {
                restClient.delete().uri(EVENTS_URL + "/{id}", eventId)
                        .headers(h -> h.setBearerAuth(token))
                        .retrieve()
                        .toBodilessEntity();
            } catch (HttpClientErrorException.NotFound | HttpClientErrorException.Gone alreadyDeleted) {
                // nothing left to delete
            }
        });
    }

    private void send(HttpMethod method, String token, Map<String, Object> event, String url, Object... urlVariables) {
        restClient.method(method).uri(url, urlVariables)
                .headers(h -> h.setBearerAuth(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(event)
                .retrieve()
                .toBodilessEntity();
    }

    /** The stored token of this user; Spring refreshes it first when it has expired. */
    private Optional<String> accessToken(String username) {
        OAuth2AuthorizedClient client = authorizedClients.authorize(
                OAuth2AuthorizeRequest.withClientRegistrationId("google").principal(username).build());
        return Optional.ofNullable(client).map(c -> c.getAccessToken().getTokenValue());
    }

    private static Map<String, Object> eventBody(Task task) {
        Map<String, Object> body = new HashMap<>();
        body.put("id", task.getCalendarEventId());
        body.put("status", "confirmed"); // brings back an event that was deleted in Google
        body.put("summary", task.getTitle());
        body.put("reminders", Map.of(
                "useDefault", false,
                "overrides", List.of(Map.of("method", "popup", "minutes", 30))));
        String zone = task.getTimeZone() != null ? task.getTimeZone() : "UTC";
        body.put("start", eventTime(task.getStartTime(), zone));
        // Google rejects events without an end
        LocalDateTime end = task.getEndTime() != null ? task.getEndTime() : task.getStartTime().plusHours(1);
        body.put("end", eventTime(end, zone));
        return body;
    }

    private static Map<String, String> eventTime(LocalDateTime time, String zone) {
        return Map.of("dateTime", time.format(DateTimeFormatter.ISO_DATE_TIME), "timeZone", zone);
    }
}

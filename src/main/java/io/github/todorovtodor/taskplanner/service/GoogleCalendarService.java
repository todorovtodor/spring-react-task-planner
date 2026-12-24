package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.model.Task;
import io.github.todorovtodor.taskplanner.model.User;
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
 * Failures are thrown to the caller, which decides whether they matter.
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

    /** Creates the event and remembers its id on the task. */
    public void createEventForTask(User user, Task task) {
        if (task.getStartTime() == null) return;
        accessToken(user).ifPresent(token -> {
            CreatedEvent created = restClient.post().uri(EVENTS_URL)
                    .headers(h -> h.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(eventBody(task))
                    .retrieve()
                    .body(CreatedEvent.class);
            if (created != null) {
                task.setCalendarEventId(created.id());
            }
        });
    }

    public void updateEventForTask(User user, Task task) {
        if (task.getCalendarEventId() == null || task.getStartTime() == null) return;
        accessToken(user).ifPresent(token ->
                restClient.put().uri(EVENTS_URL + "/{id}", task.getCalendarEventId())
                        .headers(h -> h.setBearerAuth(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(eventBody(task))
                        .retrieve()
                        .toBodilessEntity());
    }

    /** An event that is already gone counts as deleted. */
    public void deleteEventForTask(User user, Task task) {
        if (task.getCalendarEventId() == null) return;
        accessToken(user).ifPresent(token -> {
            try {
                restClient.method(HttpMethod.DELETE).uri(EVENTS_URL + "/{id}", task.getCalendarEventId())
                        .headers(h -> h.setBearerAuth(token))
                        .retrieve()
                        .toBodilessEntity();
            } catch (HttpClientErrorException.NotFound | HttpClientErrorException.Gone alreadyDeleted) {
                // nothing left to delete
            }
        });
    }

    /** The stored token of this user; Spring refreshes it first when it has expired. */
    private Optional<String> accessToken(User user) {
        OAuth2AuthorizedClient client = authorizedClients.authorize(
                OAuth2AuthorizeRequest.withClientRegistrationId("google").principal(user.getUsername()).build());
        return Optional.ofNullable(client).map(c -> c.getAccessToken().getTokenValue());
    }

    private static Map<String, Object> eventBody(Task task) {
        Map<String, Object> body = new HashMap<>();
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

    private record CreatedEvent(String id) {}
}

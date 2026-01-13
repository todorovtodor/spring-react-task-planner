package com.example.todoapp.service;

import com.example.todoapp.model.Task;
import com.example.todoapp.model.User;
import com.example.todoapp.repository.UserRepository;
import com.example.todoapp.repository.TaskRepository;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

@Service
public class GoogleCalendarService {
    private static final Logger logger = LoggerFactory.getLogger(GoogleCalendarService.class);

    private final RestTemplate restTemplate = new RestTemplate();
    private final UserRepository userRepository;
    private final OAuth2AuthorizedClientService authorizedClientService;
    private final ClientRegistrationRepository clientRegistrationRepository;
    private final TaskRepository taskRepository;

    @Value("${spring.security.oauth2.client.registration.google.client-id}")
    private String clientId;
    @Value("${spring.security.oauth2.client.registration.google.client-secret}")
    private String clientSecret;

    public GoogleCalendarService(UserRepository userRepository, OAuth2AuthorizedClientService authorizedClientService, ClientRegistrationRepository clientRegistrationRepository, TaskRepository taskRepository) {
        this.userRepository = userRepository;
        this.authorizedClientService = authorizedClientService;
        this.clientRegistrationRepository = clientRegistrationRepository;
        this.taskRepository = taskRepository;
    }

    public void createEventForTask(User user, Task task) {
        if (task.getStartTime() == null) return;
        
        logger.info("Creating Google Calendar event for task {} by user {}", task.getId(), user.getUsername());
        
        String token = null;
        OAuth2AuthorizedClient client = loadAuthorizedClientForUser(user);
        if (client != null) {
            token = client.getAccessToken().getTokenValue();
            logger.info("Found OAuth2AuthorizedClient for user {}", user.getUsername());
        } else {
            if (user.getProviderAccessToken() != null) {
                token = user.getProviderAccessToken();
                logger.info("Using stored provider access token for user {}", user.getUsername());
            }
        }
        
        if (token == null) {
            logger.warn("No access token available for user {}", user.getUsername());
            return;
        }

        try {
            postEventWithToken(user, task, token);
        } catch (HttpClientErrorException.Unauthorized e) {
            logger.info("Access token expired, attempting refresh for user {}", user.getUsername());
            if (client != null && client.getRefreshToken() != null) {
                boolean refreshed = refreshAccessTokenWithRefreshToken(user, client.getRefreshToken().getTokenValue());
                if (refreshed) {                   
                    postEventWithToken(user, task, user.getProviderAccessToken());
                }
            }
        } catch (Exception e) {
            logger.error("Failed to create Google Calendar event", e);
        }
    }

    private void postEventWithToken(User user, Task task, String token) {
        String url = "https://www.googleapis.com/calendar/v3/calendars/primary/events";
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> body = new HashMap<>();
        body.put("summary", task.getTitle());

        if (task.getStartTime() != null) {
            String tz = task.getTimeZone() != null ? task.getTimeZone() : "UTC";
            body.put("start", Map.of(
                "dateTime", task.getStartTime().format(DateTimeFormatter.ISO_DATE_TIME),
                "timeZone", tz
            ));
        }
        if (task.getEndTime() != null) {
            String tz = task.getTimeZone() != null ? task.getTimeZone() : "UTC";
            body.put("end", Map.of(
                "dateTime", task.getEndTime().format(DateTimeFormatter.ISO_DATE_TIME),
                "timeZone", tz
            ));
        }

        body.put("reminders", Map.of(
            "useDefault", false,
            "overrides", java.util.List.of(
                Map.of("method", "popup", "minutes", 30)
            )
        ));

        logger.info("Posting Google Calendar event: title={}, start={}, end={}", 
            task.getTitle(), task.getStartTime(), task.getEndTime());
        
        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);
        try {
            ResponseEntity<Map> resp = restTemplate.postForEntity(url, request, Map.class);
            logger.info("Google Calendar API response: status={}, body={}", resp.getStatusCode(), resp.getBody());
            
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                Object id = resp.getBody().get("id");
                if (id != null) {
                    String eventId = id.toString();
                    task.setCalendarEventId(eventId);
                    try {
                        taskRepository.save(task);
                    } catch (Exception ex) {
                        logger.warn("Failed to save task with calendarEventId", ex);
                    }
                    logger.info("Google Calendar event created, id={}", eventId);
                    return;
                }
            }
            logger.info("Google Calendar event created, status={}", resp.getStatusCode());
        } catch (Exception e) {
            logger.error("Error calling Google Calendar API", e);
            throw new RuntimeException(e);
        }
    }

    public void updateEventForTask(User user, Task task) {
        if (task.getCalendarEventId() == null) return;
        
        logger.info("Updating Google Calendar event {} for task {} by user {}", 
            task.getCalendarEventId(), task.getId(), user.getUsername());
        
        String token = null;
        OAuth2AuthorizedClient client = loadAuthorizedClientForUser(user);
        if (client != null) {
            token = client.getAccessToken().getTokenValue();
            logger.info("Found OAuth2AuthorizedClient for user {}", user.getUsername());
        } else {
            if (user.getProviderAccessToken() != null) {
                token = user.getProviderAccessToken();
                logger.info("Using stored provider access token for user {}", user.getUsername());
            }
        }
        
        if (token == null) {
            logger.warn("No access token available for user {}", user.getUsername());
            return;
        }
        
        try {
            updateEventWithToken(user, task, token);
        } catch (HttpClientErrorException.Unauthorized e) {
            logger.info("Access token expired, attempting refresh for user {}", user.getUsername());
            if (client != null && client.getRefreshToken() != null) {
                boolean refreshed = refreshAccessTokenWithRefreshToken(user, client.getRefreshToken().getTokenValue());
                if (refreshed) {
                    updateEventWithToken(user, task, user.getProviderAccessToken());
                }
            }
        } catch (Exception e) {
            logger.error("Failed to update Google Calendar event", e);
        }
    }

    public void deleteEventForTask(User user, Task task) {
        if (task.getCalendarEventId() == null) return;
        
        logger.info("Deleting Google Calendar event {} for task {} by user {}", 
            task.getCalendarEventId(), task.getId(), user.getUsername());
        
        String token = null;
        OAuth2AuthorizedClient client = loadAuthorizedClientForUser(user);
        if (client != null) {
            token = client.getAccessToken().getTokenValue();
            logger.info("Found OAuth2AuthorizedClient for user {}", user.getUsername());
        } else {
            if (user.getProviderAccessToken() != null) {
                token = user.getProviderAccessToken();
                logger.info("Using stored provider access token for user {}", user.getUsername());
            }
        }
        
        if (token == null) {
            logger.warn("No access token available for user {}", user.getUsername());
            return;
        }
        
        try {
            deleteEventWithToken(user, task, token);
        } catch (HttpClientErrorException.Unauthorized e) {
            if (client != null && client.getRefreshToken() != null) {
                boolean refreshed = refreshAccessTokenWithRefreshToken(user, client.getRefreshToken().getTokenValue());
                if (refreshed) {
                    deleteEventWithToken(user, task, user.getProviderAccessToken());
                    return;
                }
            }
            throw new IllegalStateException("Unable to refresh access token for user: " + user.getUsername(), e);
        } catch (HttpClientErrorException.NotFound e) {
            logger.info("Google Calendar event not found or already deleted: {}", task.getCalendarEventId());
            return;
        } catch (HttpClientErrorException.Forbidden e) {
            logger.warn("Forbidden deleting Google Calendar event: {} - {}", task.getCalendarEventId(), e.getMessage());
            throw e;
        } catch (Exception e) {
            logger.error("Failed to delete Google Calendar event", e);
            throw new RuntimeException(e);
        }
    }

    private OAuth2AuthorizedClient loadAuthorizedClientForUser(User user) {
        String registrationId = "google";
        OAuth2AuthorizedClient client = authorizedClientService.loadAuthorizedClient(registrationId, user.getUsername());
        if (client != null) return client;

        if (user.getProviderId() != null) {
            client = authorizedClientService.loadAuthorizedClient(registrationId, user.getProviderId());
            if (client != null) return client;
        }

        if (user.getEmail() != null) {
            client = authorizedClientService.loadAuthorizedClient(registrationId, user.getEmail());
            if (client != null) return client;
        }

        try {
            String legacy = user.getUsername() + "_google";
            client = authorizedClientService.loadAuthorizedClient(registrationId, legacy);
            if (client != null) return client;
        } catch (Exception ignored) {}

        return null;
    }

    private void updateEventWithToken(User user, Task task, String token) {
        String eventId = task.getCalendarEventId();
        if (eventId == null) return;
        
        String url = "https://www.googleapis.com/calendar/v3/calendars/primary/events/" + eventId;
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        
        Map<String, Object> body = new HashMap<>();
        body.put("summary", task.getTitle());
        
        if (task.getStartTime() != null) {
            String tz = task.getTimeZone() != null ? task.getTimeZone() : "UTC";
            body.put("start", Map.of(
                "dateTime", task.getStartTime().format(DateTimeFormatter.ISO_DATE_TIME),
                "timeZone", tz
            ));
        }
        if (task.getEndTime() != null) {
            String tz = task.getTimeZone() != null ? task.getTimeZone() : "UTC";
            body.put("end", Map.of(
                "dateTime", task.getEndTime().format(DateTimeFormatter.ISO_DATE_TIME),
                "timeZone", tz
            ));
        }
        
        body.put("reminders", Map.of(
            "useDefault", false,
            "overrides", java.util.List.of(
                Map.of("method", "popup", "minutes", 30)
            )
        ));

        logger.info("Updating Google Calendar event: id={}, title={}, start={}, end={}", 
            eventId, task.getTitle(), task.getStartTime(), task.getEndTime());
        
        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);
        ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.PUT, request, Map.class);
        logger.info("Updated Google Calendar event id={}, status={}", eventId, resp.getStatusCode());
    }

    private void deleteEventWithToken(User user, Task task, String token) {
        String eventId = task.getCalendarEventId();
        if (eventId == null) return;
        String url = "https://www.googleapis.com/calendar/v3/calendars/primary/events/" + eventId;
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        HttpEntity<Void> request = new HttpEntity<>(headers);
        restTemplate.exchange(url, HttpMethod.DELETE, request, Void.class);
        logger.info("Deleted Google Calendar event id={}", eventId);
    }

    private boolean refreshAccessTokenWithRefreshToken(User user, String refreshTokenValue) {
        String url = "https://oauth2.googleapis.com/token";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        ClientRegistration reg = clientRegistrationRepository.findByRegistrationId("google");
        String cid = reg != null ? reg.getClientId() : clientId;
        String csecret = reg != null ? reg.getClientSecret() : clientSecret;

        String body = "grant_type=refresh_token"
                + "&client_id=" + cid
                + "&client_secret=" + csecret
                + "&refresh_token=" + refreshTokenValue;

        HttpEntity<String> request = new HttpEntity<>(body, headers);
        try {
            ResponseEntity<Map> resp = restTemplate.postForEntity(url, request, Map.class);
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                Map<String, Object> m = resp.getBody();
                String accessToken = (String) m.get("access_token");
                Integer expiresIn = (Integer) m.get("expires_in");
                user.setProviderAccessToken(accessToken);
                if (expiresIn != null) {
                    user.setProviderTokenExpiry(java.time.Instant.now().plusSeconds(expiresIn));
                }
                userRepository.save(user);
                return true;
            }
        } catch (Exception ex) {
            logger.error("Failed to refresh access token", ex);
        }
        return false;
    }
}
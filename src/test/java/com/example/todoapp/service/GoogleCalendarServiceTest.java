package com.example.todoapp.service;

import com.example.todoapp.model.Task;
import com.example.todoapp.model.User;
import com.example.todoapp.repository.TaskRepository;
import com.example.todoapp.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AccessToken.TokenType;
import org.springframework.web.client.RestTemplate;

import java.lang.reflect.Field;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GoogleCalendarServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private OAuth2AuthorizedClientService authorizedClientService;

    @Mock
    private ClientRegistrationRepository clientRegistrationRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private RestTemplate restTemplate;

    @InjectMocks
    private GoogleCalendarService googleCalendarService;

    private User user;

    @BeforeEach
    void setup() throws Exception {
        user = new User();
        user.setUsername("alice");
        user.setEmail("alice@example.com");

        // Replace the internal RestTemplate with our mock
        Field rtField = GoogleCalendarService.class.getDeclaredField("restTemplate");
        rtField.setAccessible(true);
        rtField.set(googleCalendarService, restTemplate);
    }

    @Test
    void createEvent_skipsWhenNoStartTime() {
        Task task = new Task();
        task.setId(1L);
        task.setUser(user);
        task.setStartTime(null);

        googleCalendarService.createEventForTask(user, task);

        verifyNoInteractions(restTemplate);
        verify(taskRepository, never()).save(any());
    }

    @Test
    void createEvent_usesAuthorizedClientToken_andSavesEventId() {
        Task task = new Task();
        task.setId(2L);
        task.setUser(user);
        task.setTitle("Demo");
        task.setStartTime(LocalDateTime.now().plusDays(1));
        task.setEndTime(task.getStartTime().plusHours(1));
        task.setTimeZone("UTC");

        ClientRegistration reg = ClientRegistration.withRegistrationId("google")
                .clientId("cid")
                .authorizationUri("https://example.com/auth")
                .tokenUri("https://example.com/token")
                .redirectUri("https://example.com/redirect")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .scope("openid")
                .userInfoUri("https://example.com/userinfo")
                .userNameAttributeName("sub")
                .build();

        OAuth2AccessToken accessToken = new OAuth2AccessToken(TokenType.BEARER, "token-123", Instant.now().minusSeconds(60), Instant.now().plusSeconds(3600));
        OAuth2AuthorizedClient client = new OAuth2AuthorizedClient(reg, user.getUsername(), accessToken, null);
        when(authorizedClientService.loadAuthorizedClient("google", user.getUsername())).thenReturn(client);

        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(Map.class)))
                .thenReturn(new ResponseEntity<>(Map.of("id", "event-xyz"), HttpStatus.OK));

        googleCalendarService.createEventForTask(user, task);

        verify(restTemplate, times(1)).postForEntity(contains("calendar"), any(HttpEntity.class), eq(Map.class));
        verify(taskRepository, times(1)).save(task);
        assertThat(task.getCalendarEventId()).isEqualTo("event-xyz");
    }

    @Test
    void updateEvent_usesProviderToken_whenNoAuthorizedClient() {
        Task task = new Task();
        task.setId(3L);
        task.setUser(user);
        task.setTitle("Update demo");
        task.setCalendarEventId("evt-1");
        task.setStartTime(LocalDateTime.now().plusDays(1));
        task.setEndTime(task.getStartTime().plusHours(1));
        task.setTimeZone("UTC");

        user.setProviderAccessToken("provider-token");

        when(authorizedClientService.loadAuthorizedClient("google", user.getUsername())).thenReturn(null);
        when(restTemplate.exchange(contains("evt-1"), eq(HttpMethod.PUT), any(HttpEntity.class), eq(Map.class)))
                .thenReturn(new ResponseEntity<>(Map.of(), HttpStatus.OK));

        ArgumentCaptor<HttpEntity> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);

        googleCalendarService.updateEventForTask(user, task);

        verify(restTemplate).exchange(contains("evt-1"), eq(HttpMethod.PUT), entityCaptor.capture(), eq(Map.class));
        HttpEntity captured = entityCaptor.getValue();
        assertThat(captured.getHeaders().getFirst("Authorization")).contains("provider-token");
    }

    @Test
    void deleteEvent_usesProviderToken_whenNoAuthorizedClient() {
        Task task = new Task();
        task.setId(4L);
        task.setUser(user);
        task.setCalendarEventId("evt-2");
        user.setProviderAccessToken("provider-token");

        when(authorizedClientService.loadAuthorizedClient("google", user.getUsername())).thenReturn(null);
        when(restTemplate.exchange(contains("evt-2"), eq(HttpMethod.DELETE), any(HttpEntity.class), eq(Void.class)))
                .thenReturn(new ResponseEntity<>(HttpStatus.NO_CONTENT));

        ArgumentCaptor<HttpEntity> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);

        googleCalendarService.deleteEventForTask(user, task);

        verify(restTemplate).exchange(contains("evt-2"), eq(HttpMethod.DELETE), entityCaptor.capture(), eq(Void.class));
        HttpEntity captured = entityCaptor.getValue();
        assertThat(captured.getHeaders().getFirst("Authorization")).contains("provider-token");
    }
}

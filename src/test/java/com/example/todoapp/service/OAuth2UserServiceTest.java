package com.example.todoapp.service;

import com.example.todoapp.model.AuthProvider;
import com.example.todoapp.model.Role;
import com.example.todoapp.model.Theme;
import com.example.todoapp.model.User;
import com.example.todoapp.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OAuth2UserServiceTest {

    @Mock
    private UserRepository userRepo;

    @Mock
    private OAuth2User oAuth2User;

    @InjectMocks
    private OAuth2UserService service;

    @BeforeEach
    void setUp() {
        // Default Google OAuth2 attributes
        Map<String, Object> googleAttrs = Map.of(
                "sub", "123456789",
                "email", "test@gmail.com",
                "name", "Test User"
        );
        when(oAuth2User.getAttributes()).thenReturn(googleAttrs);
    }

    @Test
    void processOAuth2User_Google_CreatesNewUser() {
        // Arrange
        when(userRepo.findByEmail("test@gmail.com")).thenReturn(Optional.empty());
        when(userRepo.findByAuthProviderAndProviderId(AuthProvider.GOOGLE, "123456789"))
                .thenReturn(Optional.empty());
        when(userRepo.findByUsername("test")).thenReturn(Optional.empty());
        when(userRepo.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(100L);
            return u;
        });

        // Act
        User result = service.processOAuth2User("google", oAuth2User);

        // Assert
        assertThat(result.getId()).isEqualTo(100L);
        assertThat(result.getEmail()).isEqualTo("test@gmail.com");
        assertThat(result.getUsername()).isEqualTo("test");
        assertThat(result.getAuthProvider()).isEqualTo(AuthProvider.GOOGLE);
        assertThat(result.getProviderId()).isEqualTo("123456789");
        assertThat(result.getRoles()).containsExactly(Role.USER);
        assertThat(result.getTheme()).isEqualTo(Theme.LIGHT);
        assertThat(result.getPassword()).isNull();

        verify(userRepo).save(any(User.class));
    }

    @Test
    void processOAuth2User_Google_ReturnsExistingUserByEmail() {
        // Arrange
        User existing = new User();
        existing.setId(50L);
        existing.setEmail("test@gmail.com");
        existing.setUsername("existinguser");
        existing.setAuthProvider(AuthProvider.LOCAL);
        existing.setPassword("hashedPassword");

        when(userRepo.findByEmail("test@gmail.com")).thenReturn(Optional.of(existing));
        when(userRepo.save(any(User.class))).thenReturn(existing);

        // Act
        User result = service.processOAuth2User("google", oAuth2User);

        // Assert
        assertThat(result.getId()).isEqualTo(50L);
        assertThat(result.getEmail()).isEqualTo("test@gmail.com");
        assertThat(result.getAuthProvider()).isEqualTo(AuthProvider.GOOGLE);
        assertThat(result.getProviderId()).isEqualTo("123456789");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepo).save(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getProviderId()).isEqualTo("123456789");
        assertThat(saved.getAuthProvider()).isEqualTo(AuthProvider.GOOGLE);
    }

    @Test
    void processOAuth2User_Google_ReturnsExistingUserByProviderId() {
        // Arrange
        User existing = new User();
        existing.setId(75L);
        existing.setEmail("test@gmail.com");
        existing.setUsername("oauth2user");
        existing.setAuthProvider(AuthProvider.GOOGLE);
        existing.setProviderId("123456789");

        when(userRepo.findByEmail("test@gmail.com")).thenReturn(Optional.empty());
        when(userRepo.findByAuthProviderAndProviderId(AuthProvider.GOOGLE, "123456789"))
                .thenReturn(Optional.of(existing));

        // Act
        User result = service.processOAuth2User("google", oAuth2User);

        // Assert
        assertThat(result.getId()).isEqualTo(75L);
        assertThat(result.getEmail()).isEqualTo("test@gmail.com");
        verify(userRepo, never()).save(any());
    }

    @Test
    void processOAuth2User_Google_HandlesUsernameTaken() {
        // Arrange
        when(userRepo.findByEmail("test@gmail.com")).thenReturn(Optional.empty());
        when(userRepo.findByAuthProviderAndProviderId(AuthProvider.GOOGLE, "123456789"))
                .thenReturn(Optional.empty());
        when(userRepo.findByUsername("test")).thenReturn(Optional.of(new User()));
        when(userRepo.findByUsername("test_1")).thenReturn(Optional.empty());
        when(userRepo.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(200L);
            return u;
        });

        // Act
        User result = service.processOAuth2User("google", oAuth2User);

        // Assert
        assertThat(result.getUsername()).isEqualTo("test_1");
        verify(userRepo).findByUsername("test");
        verify(userRepo).findByUsername("test_1");
    }

    @Test
    void processOAuth2User_Facebook_CreatesNewUser() {
        // Arrange
        Map<String, Object> fbAttrs = Map.of(
                "id", "fb123456",
                "email", "fbuser@facebook.com",
                "name", "Facebook User"
        );
        when(oAuth2User.getAttributes()).thenReturn(fbAttrs);
        when(userRepo.findByEmail("fbuser@facebook.com")).thenReturn(Optional.empty());
        when(userRepo.findByAuthProviderAndProviderId(AuthProvider.FACEBOOK, "fb123456"))
                .thenReturn(Optional.empty());
        when(userRepo.findByUsername("fbuser_facebook")).thenReturn(Optional.empty());
        when(userRepo.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(300L);
            return u;
        });

        // Act
        User result = service.processOAuth2User("facebook", oAuth2User);

        // Assert
        assertThat(result.getEmail()).isEqualTo("fbuser@facebook.com");
        assertThat(result.getUsername()).isEqualTo("fbuser_facebook");
        assertThat(result.getAuthProvider()).isEqualTo(AuthProvider.FACEBOOK);
        assertThat(result.getProviderId()).isEqualTo("fb123456");
    }

    @Test
    void processOAuth2User_ThrowsWhenEmailMissing() {
        // Arrange
        Map<String, Object> noEmail = Map.of(
                "sub", "123456789",
                "name", "Test User"
        );
        when(oAuth2User.getAttributes()).thenReturn(noEmail);

        // Act & Assert
        assertThatThrownBy(() -> service.processOAuth2User("google", oAuth2User))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Email not available from google");
    }

    @Test
    void processOAuth2User_ThrowsWhenEmailEmpty() {
        // Arrange
        Map<String, Object> emptyEmail = Map.of(
                "sub", "123456789",
                "email", "",
                "name", "Test User"
        );
        when(oAuth2User.getAttributes()).thenReturn(emptyEmail);

        // Act & Assert
        assertThatThrownBy(() -> service.processOAuth2User("google", oAuth2User))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Email not available from google");
    }
}

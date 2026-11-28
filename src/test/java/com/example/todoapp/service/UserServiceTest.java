package com.example.todoapp.service;

import com.example.todoapp.model.Role;
import com.example.todoapp.model.Theme;
import com.example.todoapp.model.User;
import com.example.todoapp.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepo;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JavaMailSender mailSender;

    private UserService service;

    @Captor
    private ArgumentCaptor<SimpleMailMessage> mailCaptor;

    private User existingUser;

    @BeforeEach
    void setUp() {
        service = new UserService(userRepo, passwordEncoder, Optional.of(mailSender));
        existingUser = new User();
        existingUser.setId(42L);
        existingUser.setUsername("todor");
        existingUser.setPassword("oldEncoded");
        existingUser.setEmail("old@example.com");
        existingUser.setRoles(Set.of(Role.USER));
        existingUser.setTheme(Theme.LIGHT);
    }

    @Test
    void register_ShouldSaveUserWithEncodedPasswordAndSendWelcomeEmail() {
        // arrange
        when(passwordEncoder.encode("secret")).thenReturn("encodedSecret");
        when(userRepo.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(100L);
            return u;
        });

        // act
        User saved = service.register("ivan", "secret", "ivan@example.com");

        // assert
        assertThat(saved.getId()).isEqualTo(100L);
        assertThat(saved.getUsername()).isEqualTo("ivan");
        assertThat(saved.getPassword()).isEqualTo("encodedSecret");
        assertThat(saved.getEmail()).isEqualTo("ivan@example.com");
        assertThat(saved.getRoles()).containsExactly(Role.USER);
        assertThat(saved.getTheme()).isEqualTo(Theme.LIGHT);

        verify(passwordEncoder).encode("secret");
        verify(userRepo).save(any(User.class));
        verify(mailSender).send(mailCaptor.capture());

        SimpleMailMessage msg = mailCaptor.getValue();
        assertThat(msg.getTo()).containsExactly("ivan@example.com");
        assertThat(msg.getSubject()).isEqualTo("Welcome to To-Do App!");
        assertThat(msg.getText())
                .contains("Hello, ivan!")
                .contains("Thank you for registering")
                .contains("Start adding tasks");
    }

    @Test
    void register_ShouldThrowWhenUsernameAlreadyExists() {
        // arrange: simulate findByUsername returning an existing user
        when(userRepo.findByUsername("todor"))
                .thenReturn(Optional.of(existingUser));

        // act & assert
        assertThatThrownBy(() -> service.register("todor", "anything", "x@x.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Username already exists: todor");
    }

    @Test
    void updateProfile_ShouldChangeEmailAndPasswordWhenProvided() {
        // arrange
        when(userRepo.findById(42L)).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.encode("newpass")).thenReturn("encNew");
        when(userRepo.save(existingUser)).thenReturn(existingUser);

        // act
        User updated = service.updateProfile(42L, "new@example.com", "newpass");

        // assert
        assertThat(updated.getEmail()).isEqualTo("new@example.com");
        assertThat(updated.getPassword()).isEqualTo("encNew");
        verify(passwordEncoder).encode("newpass");
        verify(userRepo).findById(42L);
        verify(userRepo).save(existingUser);
    }

    @Test
    void updateProfile_ShouldOnlyChangeEmailWhenPasswordBlank() {
        // arrange
        when(userRepo.findById(42L)).thenReturn(Optional.of(existingUser));
        when(userRepo.save(existingUser)).thenReturn(existingUser);

        // act
        User updated = service.updateProfile(42L, "only@example.com", "   ");

        // assert
        assertThat(updated.getEmail()).isEqualTo("only@example.com");
        assertThat(updated.getPassword()).isEqualTo("oldEncoded");
        verify(passwordEncoder, never()).encode(anyString());
        verify(userRepo).save(existingUser);
    }

    @Test
    void updateProfile_ShouldThrowWhenUserNotFound() {
        // arrange
        when(userRepo.findById(99L)).thenReturn(Optional.empty());

        // act & assert
        assertThatThrownBy(() -> service.updateProfile(99L, "x@x", "p"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("User not found with ID: 99");
    }

    @Test
    void updateTheme_ShouldChangeTheme() {
        // arrange
        when(userRepo.findById(42L)).thenReturn(Optional.of(existingUser));
        when(userRepo.save(existingUser)).thenReturn(existingUser);

        // act
        User updated = service.updateTheme(42L, Theme.DARK);

        // assert
        assertThat(updated.getTheme()).isEqualTo(Theme.DARK);
        verify(userRepo).findById(42L);
        verify(userRepo).save(existingUser);
    }

    @Test
    void updateTheme_ShouldThrowWhenUserNotFound() {
        // arrange
        when(userRepo.findById(123L)).thenReturn(Optional.empty());

        // act & assert
        assertThatThrownBy(() -> service.updateTheme(123L, Theme.DARK))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("User not found with ID: 123");
    }
}

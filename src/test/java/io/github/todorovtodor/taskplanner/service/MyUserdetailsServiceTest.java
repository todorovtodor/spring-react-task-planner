package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.model.Role;
import io.github.todorovtodor.taskplanner.model.User;
import io.github.todorovtodor.taskplanner.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MyUserdetailsServiceTest {

    @Mock
    private UserRepository userRepo;

    @InjectMocks
    private MyUserDetailsService service;

    @Test
    void loadUserByUsername_UserFound_ReturnsUserDetails() {
        User u = new User();
        u.setUsername("john");
        u.setPassword("pass");
        u.setRoles(Set.of(Role.USER, Role.ADMIN));
        when(userRepo.findByUsernameOrEmail("john", "john")).thenReturn(Optional.of(u)); // Updated mock setup

        UserDetails details = service.loadUserByUsername("john");

        assertThat(details.getUsername()).isEqualTo("john");
        assertThat(details.getPassword()).isEqualTo("pass");
        assertThat(details.getAuthorities())
                .extracting("authority")
                .containsExactlyInAnyOrder("ROLE_USER", "ROLE_ADMIN");
    }

    @Test
    void loadUserByUsername_NotFound_ThrowsException() {
        when(userRepo.findByUsernameOrEmail("ghost", "ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("ghost"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessageContaining("User not found: ghost"); // Match the exact exception message
    }
}

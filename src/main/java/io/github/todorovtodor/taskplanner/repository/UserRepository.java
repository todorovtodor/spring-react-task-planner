package io.github.todorovtodor.taskplanner.repository;

import io.github.todorovtodor.taskplanner.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    Optional<User> findByEmailIgnoreCase(String email);
    Optional<User> findByUsernameOrEmail(String username, String email);
    Optional<User> findByProviderId(String providerId);
}

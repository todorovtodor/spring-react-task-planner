package com.example.todoapp.repository;

import com.example.todoapp.model.AuthProvider;
import com.example.todoapp.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    Optional<User> findByEmail(String email);
    Optional<User> findByUsernameOrEmail(String username, String email);
    Optional<User> findByAuthProviderAndProviderId(AuthProvider authProvider, String providerId);
}

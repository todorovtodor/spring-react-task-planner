package com.example.todoapp.repository;

import com.example.todoapp.model.Task;
import com.example.todoapp.model.User;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByStartTimeBetween(LocalDateTime start, LocalDateTime end);

    List<Task> findAllByUser(User user, Sort sort);
    List<Task> findByUserAndCompleted(User user, boolean completed, Sort sort);
    List<Task> findByUserAndTitleContainingIgnoreCase(User user, String title, Sort sort);
    List<Task> findByUserAndCompletedAndTitleContainingIgnoreCase(User user, boolean completed, String title, Sort sort);
}


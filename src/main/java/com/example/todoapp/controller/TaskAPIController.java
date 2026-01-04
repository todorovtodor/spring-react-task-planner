package com.example.todoapp.controller;

import com.example.todoapp.model.Task;
import com.example.todoapp.model.User;
import com.example.todoapp.repository.TaskRepository;
import com.example.todoapp.repository.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/tasks")
public class TaskAPIController {

    private final TaskRepository taskRepo;
    private final UserRepository userRepo;


    public TaskAPIController(TaskRepository taskRepo, UserRepository userRepo) {
        this.taskRepo = taskRepo;
        this.userRepo = userRepo;
    }

    // Малък помощен метод за извличане на User entity от базата
    private User currentUser(UserDetails ud) {
        return userRepo.findByUsername(ud.getUsername())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Потребителят не е намерен: " + ud.getUsername()));
    }

    @Operation(summary = "Извличане на всички задачи на текущия потребител")
    @GetMapping
    public List<Task> getAll(@AuthenticationPrincipal UserDetails ud) {
        User user = currentUser(ud);
        return taskRepo.findAllByUser(user, Sort.by("dueDate").ascending());
    }

    @Operation(summary = "Създаване на нова задача")
    @PostMapping
    public ResponseEntity<Task> create(
            @Valid @RequestBody Task task,
            @AuthenticationPrincipal UserDetails ud
    ) {
        User user = currentUser(ud);
        task.setUser(user);
        Task saved = taskRepo.save(task);
        return ResponseEntity
                .created(URI.create("/api/tasks/" + saved.getId()))
                .body(saved);
    }

    @Operation(summary = "Редакция на съществуваща задача")
    @PutMapping("/{id}")
    public ResponseEntity<Task> update(
            @PathVariable Long id,
            @Valid @RequestBody Task updated,
            @AuthenticationPrincipal UserDetails ud
    ) {
        User user = currentUser(ud);
        Task existing = taskRepo.findById(id)
                .filter(t -> t.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new IllegalArgumentException("Няма задача с ID: " + id));

        existing.setTitle(updated.getTitle());
        existing.setDueDate(updated.getDueDate());
        existing.setPriority(updated.getPriority());
        existing.setCompleted(updated.isCompleted());
        Task saved = taskRepo.save(existing);

        return ResponseEntity.ok(saved);
    }

    @Operation(summary = "Изтриване на задача")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails ud
    ) {
        User user = currentUser(ud);
        Task existing = taskRepo.findById(id)
                .filter(t -> t.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new IllegalArgumentException("Няма задача с ID: " + id));

        taskRepo.delete(existing);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Филтриране по краен срок за напомняне")
    @GetMapping("/due/{date}")
    public List<Task> getByDueDate(
            @PathVariable LocalDate date,
            @AuthenticationPrincipal UserDetails ud
    ) {
        User user = currentUser(ud);
        return taskRepo.findByDueDate(date).stream()
                .filter(t -> t.getUser().getId().equals(user.getId()))
                .toList();
    }
}
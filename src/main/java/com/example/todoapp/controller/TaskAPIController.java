package com.example.todoapp.controller;

import com.example.todoapp.model.Task;
import com.example.todoapp.model.User;
import com.example.todoapp.repository.TaskRepository;
import com.example.todoapp.repository.UserRepository;
import com.example.todoapp.service.GoogleCalendarService;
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
    private final GoogleCalendarService googleCalendarService;

    public TaskAPIController(TaskRepository taskRepo, UserRepository userRepo, GoogleCalendarService googleCalendarService) {
        this.taskRepo = taskRepo;
        this.userRepo = userRepo;
        this.googleCalendarService = googleCalendarService;
    }

    @Operation(summary = "Извличане на всички задачи на текущия потребител")
    @GetMapping
    public List<Task> getAll(@RequestParam("userId") Long userId) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Потребителят не е намерен: " + userId));
        return taskRepo.findAllByUser(user, Sort.by("startTime").ascending());
    }

    @Operation(summary = "Създаване на нова задача")
    @PostMapping
    public ResponseEntity<Task> create(
            @Valid @RequestBody Task task,
            @RequestParam("userId") Long userId
    ) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Потребителят не е намерен: " + userId));
        task.setUser(user);
        if (task.getTimeZone() == null || task.getTimeZone().isEmpty()) {
            task.setTimeZone("UTC");
        }
        Task saved = taskRepo.save(task);
        
        try {
            googleCalendarService.createEventForTask(user, saved);
        } catch (Exception e) {
            System.err.println("Failed to create Google Calendar event: " + e.getMessage());
        }
        
        return ResponseEntity
                .created(URI.create("/api/tasks/" + saved.getId()))
                .body(saved);
    }

    @Operation(summary = "Редакция на съществуваща задача")
    @PutMapping("/{id}")
    public ResponseEntity<Task> update(
            @PathVariable Long id,
            @Valid @RequestBody Task updated,
            @RequestParam("userId") Long userId
    ) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Потребителят не е намерен: " + userId));
        Task existing = taskRepo.findById(id)
                .filter(t -> t.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new IllegalArgumentException("Няма задача с ID: " + id));

        boolean titleOrTimeChanged = !existing.getTitle().equals(updated.getTitle()) ||
                !java.util.Objects.equals(existing.getStartTime(), updated.getStartTime()) ||
                !java.util.Objects.equals(existing.getEndTime(), updated.getEndTime());
        
        existing.setTitle(updated.getTitle());
        existing.setStartTime(updated.getStartTime());
        existing.setEndTime(updated.getEndTime());
        existing.setPriority(updated.getPriority());
        existing.setCompleted(updated.isCompleted());
        Task saved = taskRepo.save(existing);

        if (titleOrTimeChanged && saved.getCalendarEventId() != null && saved.getStartTime() != null) {
            try {
                googleCalendarService.updateEventForTask(user, saved);
            } catch (Exception e) {
                System.err.println("Failed to update Google Calendar event: " + e.getMessage());
            }
        }

        return ResponseEntity.ok(saved);
    }

    @Operation(summary = "Изтриване на задача")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @RequestParam("userId") Long userId
    ) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Потребителят не е намерен: " + userId));
        Task existing = taskRepo.findById(id)
                .filter(t -> t.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new IllegalArgumentException("Няма задача с ID: " + id));

        try {
            googleCalendarService.deleteEventForTask(user, existing);
        } catch (Exception e) {
            System.err.println("Failed to delete Google Calendar event: " + e.getMessage());
        }
        
        taskRepo.delete(existing);
        return ResponseEntity.noContent().build();
    }
}
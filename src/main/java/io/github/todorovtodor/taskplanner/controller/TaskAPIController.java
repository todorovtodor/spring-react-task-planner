package io.github.todorovtodor.taskplanner.controller;

import io.github.todorovtodor.taskplanner.dto.TaskDto;
import io.github.todorovtodor.taskplanner.model.User;
import io.github.todorovtodor.taskplanner.service.TaskService;
import io.github.todorovtodor.taskplanner.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.security.Principal;
import java.util.List;

/** Tasks of the logged-in user. The owner always comes from the session, never from the request. */
@RestController
@RequestMapping("/api/tasks")
public class TaskAPIController {

    private final TaskService taskService;
    private final UserService userService;

    public TaskAPIController(TaskService taskService, UserService userService) {
        this.taskService = taskService;
        this.userService = userService;
    }

    @Operation(summary = "List the tasks of the current user")
    @GetMapping
    public List<TaskDto> getAll(Principal principal) {
        return taskService.findAllForUser(currentUser(principal));
    }

    @Operation(summary = "Create a task")
    @PostMapping
    public ResponseEntity<TaskDto> create(@Valid @RequestBody TaskDto dto, Principal principal) {
        TaskDto saved = taskService.create(currentUser(principal), dto);
        return ResponseEntity.created(URI.create("/api/tasks/" + saved.getId())).body(saved);
    }

    @Operation(summary = "Update a task")
    @PutMapping("/{id}")
    public TaskDto update(@PathVariable Long id, @Valid @RequestBody TaskDto dto, Principal principal) {
        return taskService.update(currentUser(principal), id, dto);
    }

    @Operation(summary = "Delete a task")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, Principal principal) {
        taskService.delete(currentUser(principal), id);
        return ResponseEntity.noContent().build();
    }

    private User currentUser(Principal principal) {
        return userService.getByUsername(principal.getName());
    }
}

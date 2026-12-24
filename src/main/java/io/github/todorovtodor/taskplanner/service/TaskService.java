package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.dto.TaskDto;
import io.github.todorovtodor.taskplanner.mapper.TaskMapper;
import io.github.todorovtodor.taskplanner.model.Priority;
import io.github.todorovtodor.taskplanner.model.Task;
import io.github.todorovtodor.taskplanner.model.User;
import io.github.todorovtodor.taskplanner.repository.TaskRepository;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * Task operations, always scoped to the owning user. A task that belongs to somebody else is
 * reported as "not found" so its existence is not leaked.
 * Google Calendar sync is best effort: a calendar failure never blocks the task operation.
 */
@Service
public class TaskService {
    private static final Logger logger = LoggerFactory.getLogger(TaskService.class);

    private final TaskRepository repo;
    private final TaskMapper mapper;
    private final GoogleCalendarService calendarService;

    public TaskService(TaskRepository repo, TaskMapper mapper, GoogleCalendarService calendarService) {
        this.repo = repo;
        this.mapper = mapper;
        this.calendarService = calendarService;
    }

    @Transactional(readOnly = true)
    public List<TaskDto> findAllForUser(User user) {
        return repo.findAllByUser(user, Sort.by("startTime").ascending()).stream()
                .map(mapper::toDto)
                .toList();
    }

    @Transactional
    public TaskDto create(User user, TaskDto dto) {
        Task task = mapper.toEntity(dto);
        task.setUser(user);
        if (task.getPriority() == null) {
            task.setPriority(Priority.MEDIUM);
        }
        if (task.getTimeZone() == null || task.getTimeZone().isBlank()) {
            task.setTimeZone("UTC");
        }
        Task saved = repo.save(task);
        syncCalendar("create", () -> calendarService.createEventForTask(user, saved));
        return mapper.toDto(saved);
    }

    @Transactional
    public TaskDto update(User user, Long id, TaskDto dto) {
        Task existing = findOwned(user, id);

        String timeZone = dto.getTimeZone() == null || dto.getTimeZone().isBlank()
                ? existing.getTimeZone() : dto.getTimeZone();
        boolean calendarRelevantChange = !Objects.equals(existing.getTitle(), dto.getTitle())
                || !Objects.equals(existing.getTimeZone(), timeZone)
                || !Objects.equals(existing.getStartTime(), dto.getStartTime())
                || !Objects.equals(existing.getEndTime(), dto.getEndTime());

        existing.setTitle(dto.getTitle());
        existing.setCompleted(dto.isCompleted());
        existing.setStartTime(dto.getStartTime());
        existing.setEndTime(dto.getEndTime());
        existing.setTimeZone(timeZone);
        if (dto.getPriority() != null) {
            existing.setPriority(dto.getPriority());
        }
        Task saved = repo.save(existing);

        if (calendarRelevantChange) {
            syncCalendar("update", () -> updateCalendar(user, saved));
        }
        return mapper.toDto(saved);
    }

    @Transactional
    public void delete(User user, Long id) {
        Task existing = findOwned(user, id);
        syncCalendar("delete", () -> calendarService.deleteEventForTask(user, existing));
        repo.delete(existing);
    }

    private Task findOwned(User user, Long id) {
        return repo.findById(id)
                .filter(t -> t.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new EntityNotFoundException("Task not found: " + id));
    }

    private void updateCalendar(User user, Task task) {
        if (task.getCalendarEventId() == null) {
            calendarService.createEventForTask(user, task);
        } else if (task.getStartTime() == null) {
            calendarService.deleteEventForTask(user, task);
            task.setCalendarEventId(null);
        } else {
            calendarService.updateEventForTask(user, task);
        }
    }

    private void syncCalendar(String action, Runnable call) {
        try {
            call.run();
        } catch (Exception e) {
            logger.warn("Google Calendar {} failed: {}", action, e.getMessage());
        }
    }
}

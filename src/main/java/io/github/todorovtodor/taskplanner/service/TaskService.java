package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.dto.TaskDto;
import io.github.todorovtodor.taskplanner.mapper.TaskMapper;
import io.github.todorovtodor.taskplanner.model.Priority;
import io.github.todorovtodor.taskplanner.model.Task;
import io.github.todorovtodor.taskplanner.model.User;
import io.github.todorovtodor.taskplanner.repository.TaskRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Task operations, always scoped to the owning user. A task that belongs to somebody else is
 * reported as "not found" so its existence is not leaked.
 * Google is not called here: {@link CalendarOutbox} notes the changed events and syncs them afterwards.
 */
@Service
public class TaskService {

    private final TaskRepository repo;
    private final TaskMapper mapper;
    private final CalendarOutbox calendar;

    public TaskService(TaskRepository repo, TaskMapper mapper, CalendarOutbox calendar) {
        this.repo = repo;
        this.mapper = mapper;
        this.calendar = calendar;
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
        syncCalendar(user, task);
        return mapper.toDto(repo.save(task));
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
        if (calendarRelevantChange) {
            syncCalendar(user, existing);
        }
        return mapper.toDto(repo.save(existing));
    }

    @Transactional
    public void delete(User user, Long id) {
        Task existing = findOwned(user, id);
        if (existing.getCalendarEventId() != null) {
            calendar.enqueue(user, existing.getCalendarEventId());
        }
        repo.delete(existing);
    }

    private Task findOwned(User user, Long id) {
        return repo.findById(id)
                .filter(t -> t.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new EntityNotFoundException("Task not found: " + id));
    }

    /** Only tasks with a start time have an event. We choose its id, so a repeated create can't make a second one. */
    private void syncCalendar(User user, Task task) {
        if (task.getCalendarEventId() == null && task.getStartTime() != null) {
            task.setCalendarEventId(UUID.randomUUID().toString().replace("-", ""));
        }
        if (task.getCalendarEventId() != null) {
            calendar.enqueue(user, task.getCalendarEventId());
        }
        if (task.getStartTime() == null) {
            task.setCalendarEventId(null);
        }
    }
}

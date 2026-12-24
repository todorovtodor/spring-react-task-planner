package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.dto.TaskDto;
import io.github.todorovtodor.taskplanner.mapper.TaskMapper;
import io.github.todorovtodor.taskplanner.model.Priority;
import io.github.todorovtodor.taskplanner.model.Task;
import io.github.todorovtodor.taskplanner.model.User;
import io.github.todorovtodor.taskplanner.repository.TaskRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock private TaskRepository repo;
    @Mock private TaskMapper mapper;
    @Mock private CalendarOutbox calendar;

    private TaskService service;
    private User owner;
    private User stranger;
    private Task task;
    private TaskDto dto;

    @BeforeEach
    void setUp() {
        service = new TaskService(repo, mapper, calendar);

        owner = user(1L);
        stranger = user(2L);

        LocalDateTime now = LocalDateTime.now();
        task = new Task();
        task.setId(10L);
        task.setTitle("First");
        task.setStartTime(now);
        task.setEndTime(now.plusHours(1));
        task.setUser(owner);

        dto = new TaskDto();
        dto.setId(10L);
        dto.setTitle("First");
        dto.setStartTime(task.getStartTime());
        dto.setEndTime(task.getEndTime());
    }

    private static User user(Long id) {
        User u = new User();
        u.setId(id);
        u.setUsername("user" + id);
        return u;
    }

    @Test
    void findAllForUserQueriesOnlyThatUsersTasks() {
        when(repo.findAllByUser(owner, Sort.by("startTime").ascending())).thenReturn(List.of(task));
        when(mapper.toDto(task)).thenReturn(dto);

        assertThat(service.findAllForUser(owner)).containsExactly(dto);
    }

    @Test
    void createAssignsOwnerDefaultsTimeZoneAndSyncsCalendar() {
        Task entity = new Task();
        entity.setPriority(null); // what the mapper produces when the client omits it
        entity.setStartTime(dto.getStartTime());
        when(mapper.toEntity(dto)).thenReturn(entity);
        when(repo.save(entity)).thenReturn(entity);
        when(mapper.toDto(entity)).thenReturn(dto);

        assertThat(service.create(owner, dto)).isEqualTo(dto);

        assertThat(entity.getUser()).isSameAs(owner);
        assertThat(entity.getTimeZone()).isEqualTo("UTC");
        assertThat(entity.getPriority()).isEqualTo(Priority.MEDIUM);
        // Google accepts ids of 5-1024 characters from 0-9 and a-v
        assertThat(entity.getCalendarEventId()).matches("[0-9a-v]{5,1024}");
        verify(calendar).enqueue(owner, entity.getCalendarEventId());
    }

    @Test
    void aTaskWithoutStartTimeGetsNoCalendarEvent() {
        Task entity = new Task();
        when(mapper.toEntity(dto)).thenReturn(entity);
        when(repo.save(entity)).thenReturn(entity);

        service.create(owner, dto);

        assertThat(entity.getCalendarEventId()).isNull();
        verify(calendar, never()).enqueue(any(), any());
    }

    @Test
    void updateChangesOwnedTask() {
        TaskDto changes = new TaskDto();
        changes.setTitle("Updated");
        changes.setCompleted(true);
        changes.setStartTime(task.getStartTime());
        changes.setEndTime(task.getEndTime());
        when(repo.findById(10L)).thenReturn(Optional.of(task));
        when(repo.save(any(Task.class))).thenAnswer(i -> i.getArgument(0));
        when(mapper.toDto(any(Task.class))).thenReturn(dto);

        service.update(owner, 10L, changes);

        ArgumentCaptor<Task> saved = ArgumentCaptor.forClass(Task.class);
        verify(repo).save(saved.capture());
        assertThat(saved.getValue().getTitle()).isEqualTo("Updated");
        assertThat(saved.getValue().isCompleted()).isTrue();
        assertThat(saved.getValue().getPriority()).isEqualTo(Priority.MEDIUM); // null in DTO keeps the old value
    }

    @Test
    void updateOfSomeoneElsesTaskIsNotFoundAndNothingIsSaved() {
        when(repo.findById(10L)).thenReturn(Optional.of(task));

        assertThatThrownBy(() -> service.update(stranger, 10L, dto))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("Task not found: 10");
        verify(repo, never()).save(any());
    }

    @Test
    void updateSyncsCalendarOnlyWhenTitleOrTimeChanged() {
        task.setCalendarEventId("evt");
        when(repo.findById(10L)).thenReturn(Optional.of(task));
        when(repo.save(any(Task.class))).thenAnswer(i -> i.getArgument(0));
        when(mapper.toDto(any(Task.class))).thenReturn(dto);

        TaskDto onlyCompleted = new TaskDto();
        onlyCompleted.setTitle(task.getTitle());
        onlyCompleted.setStartTime(task.getStartTime());
        onlyCompleted.setEndTime(task.getEndTime());
        onlyCompleted.setCompleted(true);
        service.update(owner, 10L, onlyCompleted);
        verify(calendar, never()).enqueue(any(), any());

        onlyCompleted.setTitle("Renamed");
        service.update(owner, 10L, onlyCompleted);
        verify(calendar).enqueue(owner, "evt");
    }

    @Test
    void updateCreatesTheEventForATaskThatHasNoneYet() {
        when(repo.findById(10L)).thenReturn(Optional.of(task));
        when(repo.save(any(Task.class))).thenAnswer(i -> i.getArgument(0));

        dto.setStartTime(dto.getStartTime().plusMinutes(5));
        service.update(owner, 10L, dto);

        assertThat(task.getCalendarEventId()).isNotNull();
        verify(calendar).enqueue(owner, task.getCalendarEventId());
    }

    @Test
    void updateRemovesTheEventOfATaskThatLosesItsStartTime() {
        task.setCalendarEventId("evt");
        when(repo.findById(10L)).thenReturn(Optional.of(task));
        when(repo.save(any(Task.class))).thenAnswer(i -> i.getArgument(0));

        dto.setStartTime(null);
        dto.setEndTime(null);
        service.update(owner, 10L, dto);

        verify(calendar).enqueue(owner, "evt");
        assertThat(task.getCalendarEventId()).isNull();
    }

    @Test
    void updateChangesTheTimeZoneAndKeepsItWhenTheClientSendsNone() {
        task.setCalendarEventId("evt");
        when(repo.findById(10L)).thenReturn(Optional.of(task));
        when(repo.save(any(Task.class))).thenAnswer(i -> i.getArgument(0));

        dto.setTimeZone("Asia/Tokyo");
        service.update(owner, 10L, dto);
        dto.setTimeZone(null);
        service.update(owner, 10L, dto);

        assertThat(task.getTimeZone()).isEqualTo("Asia/Tokyo");
        verify(calendar).enqueue(owner, "evt");
    }

    @Test
    void deleteRemovesOwnedTaskAndItsCalendarEvent() {
        task.setCalendarEventId("evt");
        when(repo.findById(10L)).thenReturn(Optional.of(task));

        service.delete(owner, 10L);

        verify(calendar).enqueue(owner, "evt");
        verify(repo).delete(task);
    }

    @Test
    void deleteOfSomeoneElsesTaskIsNotFoundAndNothingIsDeleted() {
        when(repo.findById(10L)).thenReturn(Optional.of(task));

        assertThatThrownBy(() -> service.delete(stranger, 10L))
                .isInstanceOf(EntityNotFoundException.class);
        verify(repo, never()).delete(any());
        verify(calendar, never()).enqueue(any(), any());
    }
}

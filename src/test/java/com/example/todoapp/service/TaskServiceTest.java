package com.example.todoapp.service;

import com.example.todoapp.dto.TaskDto;
import com.example.todoapp.mapper.TaskMapper;
import com.example.todoapp.model.Task;
import com.example.todoapp.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository repo;

    @Mock
    private TaskMapper mapper;

    @InjectMocks
    private TaskService service;

    private Task task1;
    private Task task2;
    private TaskDto dto1;
    private TaskDto dto2;

    @BeforeEach
    void setUp() {
        LocalDateTime now = LocalDateTime.now();
        
        task1 = new Task();
        task1.setId(1L);
        task1.setTitle("First");
        task1.setCompleted(false);
        task1.setStartTime(now);
        task1.setEndTime(now.plusHours(1));

        task2 = new Task();
        task2.setId(2L);
        task2.setTitle("Second");
        task2.setCompleted(true);
        task2.setStartTime(now.plusDays(1));
        task2.setEndTime(now.plusDays(1).plusHours(1));

        dto1 = new TaskDto();
        dto1.setId(1L);
        dto1.setTitle("First");
        dto1.setCompleted(false);
        dto1.setStartTime(task1.getStartTime());
        dto1.setEndTime(task1.getEndTime());

        dto2 = new TaskDto();
        dto2.setId(2L);
        dto2.setTitle("Second");
        dto2.setCompleted(true);
        dto2.setStartTime(task2.getStartTime());
        dto2.setEndTime(task2.getEndTime());
    }

    @Test
    void findAllReturnsMappedDtosInOrder() {
        Sort sort = Sort.by("startTime").ascending();
        when(repo.findAll(sort)).thenReturn(Arrays.asList(task1, task2));
        when(mapper.toDto(task1)).thenReturn(dto1);
        when(mapper.toDto(task2)).thenReturn(dto2);

        List<TaskDto> result = service.findAll(sort);

        assertThat(result).containsExactly(dto1, dto2);
        verify(repo).findAll(sort);
        verify(mapper).toDto(task1);
        verify(mapper).toDto(task2);
    }

    @Test
    void findByIdExisting() {
        when(repo.findById(1L)).thenReturn(Optional.of(task1));
        when(mapper.toDto(task1)).thenReturn(dto1);

        TaskDto result = service.findById(1L);

        assertThat(result).isEqualTo(dto1);
        verify(repo).findById(1L);
        verify(mapper).toDto(task1);
    }

    @Test
    void findByIdNotFoundThrows() {
        when(repo.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(99L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Task not found: 99");
    }

    @Test
    void createMapsAndSaves() {
        when(mapper.toEntity(dto1)).thenReturn(task1);
        when(repo.save(task1)).thenReturn(task1);
        when(mapper.toDto(task1)).thenReturn(dto1);

        TaskDto result = service.create(dto1);

        assertThat(result).isEqualTo(dto1);
        verify(mapper).toEntity(dto1);
        verify(repo).save(task1);
        verify(mapper).toDto(task1);
    }

    @Test
    void updateExisting() {
        LocalDateTime newTime = LocalDateTime.now().plusDays(2);
        TaskDto updated = new TaskDto();
        updated.setTitle("Updated");
        updated.setCompleted(true);
        updated.setStartTime(newTime);
        updated.setEndTime(newTime.plusHours(1));

        when(repo.findById(1L)).thenReturn(Optional.of(task1));
        when(repo.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(mapper.toDto(any(Task.class))).thenReturn(dto1);

        TaskDto result = service.update(1L, updated);

        assertThat(result).isEqualTo(dto1);
        ArgumentCaptor<Task> captor = ArgumentCaptor.forClass(Task.class);
        verify(repo).save(captor.capture());
        Task saved = captor.getValue();
        assertThat(saved.getTitle()).isEqualTo("Updated");
        assertThat(saved.isCompleted()).isTrue();
        assertThat(saved.getStartTime()).isEqualTo(updated.getStartTime());
        assertThat(saved.getEndTime()).isEqualTo(updated.getEndTime());
    }

    @Test
    void deleteByIdInvokesRepo() {
        service.delete(5L);
        verify(repo).deleteById(5L);
    }
}
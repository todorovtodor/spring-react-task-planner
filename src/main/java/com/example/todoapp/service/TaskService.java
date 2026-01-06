package com.example.todoapp.service;

import com.example.todoapp.dto.TaskDto;
import com.example.todoapp.mapper.TaskMapper;
import com.example.todoapp.model.Task;
import com.example.todoapp.repository.TaskRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class TaskService {
    private final TaskRepository repo;
    private final TaskMapper mapper;

    public TaskService(TaskRepository repo, TaskMapper mapper) {
        this.repo = repo;
        this.mapper = mapper;
    }

    public List<TaskDto> findAll(Sort sort) {
        return repo.findAll(sort).stream()
                .map(mapper::toDto)
                .collect(Collectors.toList());
    }

    public TaskDto findById(Long id) {
        Task t = repo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Task not found: " + id));
        return mapper.toDto(t);
    }

    public TaskDto create(TaskDto dto) {
        Task entity = mapper.toEntity(dto);
        Task saved = repo.save(entity);
        return mapper.toDto(saved);
    }

    public TaskDto update(Long id, TaskDto dto) {
        Task existing = repo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Task not found: " + id));
        existing.setTitle(dto.getTitle());
        existing.setCompleted(dto.isCompleted());
        existing.setStartTime(dto.getStartTime());
        existing.setEndTime(dto.getEndTime());
        existing.setPriority(dto.getPriority());
        Task saved = repo.save(existing);
        return mapper.toDto(saved);
    }

    @Transactional
    public TaskDto updateTaskAndCalendar(Long id, TaskDto dto, com.example.todoapp.model.User user, com.example.todoapp.service.GoogleCalendarService calendarService) {
        Task existing = repo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Task not found: " + id));
        
        if (!existing.getUser().getId().equals(user.getId())) {
            throw new IllegalArgumentException("Task not found: " + id);
        }
        
        existing.setTitle(dto.getTitle());
        existing.setCompleted(dto.isCompleted());
        existing.setStartTime(dto.getStartTime());
        existing.setEndTime(dto.getEndTime());
        existing.setPriority(dto.getPriority());
        Task saved = repo.save(existing);
        
        if (saved.getCalendarEventId() != null && saved.getStartTime() != null) {
            calendarService.updateEventForTask(user, saved);
        }
        
        return mapper.toDto(saved);
    }

    public void delete(Long id) {
        repo.deleteById(id);
    }

    @Transactional
    public void deleteTaskAndCalendar(Long id, com.example.todoapp.model.User user, com.example.todoapp.service.GoogleCalendarService calendarService) {
        Task t = repo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("No task with ID: " + id));

        if (!t.getUser().getId().equals(user.getId())) {
            throw new IllegalArgumentException("No task with ID: " + id);
        }

        calendarService.deleteEventForTask(user, t);

        repo.delete(t);
    }
}
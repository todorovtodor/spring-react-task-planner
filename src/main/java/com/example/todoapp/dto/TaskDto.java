package com.example.todoapp.dto;

import java.time.LocalDate;
import com.example.todoapp.model.Priority;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;

public class TaskDto {
    private Long id;

    @NotBlank(message = "Заглавието е задължително")
    private String title;

    private boolean completed;

    @FutureOrPresent(message = "Крайният срок трябва да е днес или в бъдеще")
    private LocalDate dueDate;

    private Priority priority;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean completed) { this.completed = completed; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }
}
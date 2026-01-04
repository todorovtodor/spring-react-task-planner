package com.example.todoapp.controller;

import com.example.todoapp.model.Task;
import com.example.todoapp.model.User;
import com.example.todoapp.repository.TaskRepository;
import com.example.todoapp.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import com.example.todoapp.service.TaskService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/tasks")
public class TaskController {

    private final TaskRepository taskRepo;
    private final UserRepository userRepo;
    private final com.example.todoapp.service.GoogleCalendarService calendarService;
    private final TaskService taskService;

    public TaskController(TaskRepository taskRepo,
                          UserRepository userRepo,
                          com.example.todoapp.service.GoogleCalendarService calendarService,
                          TaskService taskService) {
        this.taskRepo = taskRepo;
        this.userRepo = userRepo;
        this.calendarService = calendarService;
        this.taskService = taskService;
    }

    /** 1) List tasks & show the “new task” form */
    @GetMapping
    public String listAndForm(Model model,
                              Authentication auth) {
        // 1a) find the current User
        String username = auth.getName();
        User me = userRepo.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Unknown user: " + username));

        // 1b) load only *my* tasks
        model.addAttribute("tasks", taskRepo.findAllByUser(me, Sort.by("dueDate")));
        model.addAttribute("newTask", new Task());
        return "index";
    }

    /** 2) Add a new task */
    @PostMapping("/add")
    public String addTask(@ModelAttribute("newTask") Task task,
                          Authentication auth) {
        // look up the User again
        String username = auth.getName();
        User me = userRepo.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Unknown user: " + username));

        // attach before saving
        task.setUser(me);
        taskRepo.save(task);

        // If user has Google tokens, create calendar event
        try {
            calendarService.createEventForTask(me, task);
        } catch (Exception e) {
            // log but don't block user action
        }

        return "redirect:/tasks";
    }

    /** 3) Toggle completed */
    @PostMapping("/toggle/{id}")
    public String toggleTask(@PathVariable("id") Long id) {
        Task t = taskRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("No task with ID: " + id));
        t.setCompleted(!t.isCompleted());
        taskRepo.save(t);
        return "redirect:/tasks";
    }

    /** 4) Delete */
    @GetMapping("/delete/{id}")
    public String deleteTask(@PathVariable("id") Long id, Authentication auth) {
        String username = auth.getName();
        User me = userRepo.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Unknown user: " + username));

        // delegate to TaskService transactional deletion
        taskService.deleteTaskAndCalendar(id, me, calendarService);

        return "redirect:/tasks";
    }

    /** 5) Show edit form */
    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable("id") Long id, Model model) {
        Task t = taskRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("No task with ID: " + id));
        model.addAttribute("task", t);
        return "edit";
    }

    /** 6) Process edits */
    @PostMapping("/edit/{id}")
    public String updateTask(@PathVariable("id") Long id,
                             @ModelAttribute("task") Task updated) {
        Task existing = taskRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("No task with ID: " + id));
        existing.setTitle(updated.getTitle());
        existing.setDueDate(updated.getDueDate());
        existing.setPriority(updated.getPriority());
        existing.setCompleted(updated.isCompleted());
        taskRepo.save(existing);
        return "redirect:/tasks";
    }
}

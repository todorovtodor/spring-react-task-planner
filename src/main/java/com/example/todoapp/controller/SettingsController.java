package com.example.todoapp.controller;

import com.example.todoapp.model.Theme;
import com.example.todoapp.model.User;
import com.example.todoapp.service.UserService;
import com.example.todoapp.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class SettingsController {
    private final UserService userService;
    private final UserRepository userRepo;

    public SettingsController(UserService userService,
                              UserRepository userRepo) {
        this.userService = userService;
        this.userRepo = userRepo;
    }

    @GetMapping("/settings")
    public String showSettings(Model model, Authentication auth) {
        String username = auth.getName();
        User user = userRepo.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("User not found"));
        model.addAttribute("user", user);
        model.addAttribute("themes", Theme.values());
        return "settings";
    }

    @PostMapping("/settings")
    public String updateSettings(Authentication auth,
                                 @RequestParam Theme theme) {
        String username = auth.getName();
        User user = userRepo.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("User not found"));
        userService.updateTheme(user.getId(), theme);
        return "redirect:/settings?success";
    }

}

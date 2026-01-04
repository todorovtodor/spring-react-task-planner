package com.example.todoapp.config;

import com.example.todoapp.model.User;
import com.example.todoapp.repository.UserRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.security.Principal;

@ControllerAdvice
public class ThemeControllerAdvice {

    private final UserRepository userRepo;

    public ThemeControllerAdvice(UserRepository userRepo) {
        this.userRepo = userRepo;
    }

    /**
     * Добавя в модела атрибут "theme" навсякъде:
     *   - Ако има логнат Principal: взима му темата от базата
     *   - Ако няма логнат: връща "light"
     */
    @ModelAttribute("theme")
    public String currentTheme(Principal principal) {
        if (principal != null) {
            return userRepo.findByUsername(principal.getName())
                    .map(u -> u.getTheme().name().toLowerCase())
                    .orElse("light");
        }
        return "light";
    }
}
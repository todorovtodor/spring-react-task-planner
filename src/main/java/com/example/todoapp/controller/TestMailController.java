package com.example.todoapp.controller;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

@RestController
public class TestMailController {

    private final JavaMailSender mailSender;

    public TestMailController(Optional<JavaMailSender> mailSender) {
        this.mailSender = mailSender.orElse(null);
    }

    @GetMapping("/test-mail")
    public String sendTestEmail() {
        if (mailSender == null) {
            return "Email service is not configured";
        }
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setTo("user@example.com");                   // тук можеш да ползваш своя Mailtrap-inbox адрес
        msg.setSubject("Тестов имейл от To-Do App");
        msg.setText("Ако виждаш това в Mailtrap, SMTP конфигурацията работи.");
        mailSender.send(msg);
        return "Тестов имейл изпратен!";
    }
}


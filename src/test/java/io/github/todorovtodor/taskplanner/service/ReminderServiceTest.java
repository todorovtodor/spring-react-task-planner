package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.model.Role;
import io.github.todorovtodor.taskplanner.model.Task;
import io.github.todorovtodor.taskplanner.model.User;
import io.github.todorovtodor.taskplanner.repository.TaskRepository;
import io.github.todorovtodor.taskplanner.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

/** Runs the real query; only the mail server is replaced. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ReminderServiceTest {

    /** 19:00 in Sofia (UTC+2 in winter), 17:00 in UTC, 02:00 of the next day in Tokyo. */
    private static final Instant EVENING_IN_SOFIA = Instant.parse("2030-01-10T17:00:00Z");
    private static final String SOFIA = "Europe/Sofia";

    @Autowired ReminderService service;
    @Autowired TaskRepository tasks;
    @Autowired UserRepository users;
    @MockitoBean JavaMailSender mailSender;

    private User alice;

    @BeforeEach
    void setUp() {
        tasks.deleteAll();
        users.deleteAll();
        users.flush(); // inside the test's transaction the deletes would otherwise run after the insert below
        alice = user("alice");
    }

    @Test
    void remindsOfEveryTaskThatStartsTomorrowInOneMail() {
        task(alice, "midnight", "2030-01-11T00:00", SOFIA);
        task(alice, "late", "2030-01-11T23:59", SOFIA);
        task(alice, "today", "2030-01-10T23:59", SOFIA);
        task(alice, "day after", "2030-01-12T00:00", SOFIA);

        assertThat(mailsSentAt(EVENING_IN_SOFIA)).singleElement().satisfies(mail -> {
            assertThat(mail.getTo()).containsExactly("alice@example.com");
            assertThat(mail.getSubject()).isEqualTo("Reminders: 2 task(s) due tomorrow");
            assertThat(mail.getText()).contains("midnight at 00:00", "late at 23:59").doesNotContain("today", "day after");
        });
    }

    @Test
    void completedTasksAreNotReminded() {
        task(alice, "done", "2030-01-11T10:00", SOFIA).setCompleted(true);

        assertThat(mailsSentAt(EVENING_IN_SOFIA)).isEmpty();
    }

    @Test
    void eachTaskIsRemindedAtSevenInTheEveningOfItsOwnTimeZone() {
        task(alice, "tokyo", "2030-01-11T10:00", "Asia/Tokyo");

        assertThat(mailsSentAt(EVENING_IN_SOFIA)).isEmpty();
        assertThat(mailsSentAt(Instant.parse("2030-01-10T10:00:00Z"))).hasSize(1);
    }

    @Test
    void aTaskWithAnUnusableTimeZoneFallsBackToUtc() {
        task(alice, "old row", "2030-01-11T10:00", "Mars/Base");
        task(alice, "older row", "2030-01-11T11:00", null);

        assertThat(mailsSentAt(Instant.parse("2030-01-10T19:00:00Z"))).hasSize(1);
    }

    @Test
    void oneFailingMailDoesNotStopTheOthers() {
        task(alice, "a", "2030-01-11T10:00", SOFIA);
        task(user("bob"), "b", "2030-01-11T10:00", SOFIA);
        doThrow(new MailSendException("down")).when(mailSender).send(any(SimpleMailMessage.class));

        assertThat(mailsSentAt(EVENING_IN_SOFIA)).hasSize(2);
    }

    private List<SimpleMailMessage> mailsSentAt(Instant now) {
        service.sendReminders(now);
        ArgumentCaptor<SimpleMailMessage> mails = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, atLeast(0)).send(mails.capture());
        return mails.getAllValues();
    }

    private User user(String name) {
        User u = new User();
        u.setUsername(name);
        u.setEmail(name + "@example.com");
        u.setRoles(Set.of(Role.USER));
        return users.save(u);
    }

    private Task task(User owner, String title, String start, String zone) {
        Task t = new Task();
        t.setUser(owner);
        t.setTitle(title);
        t.setStartTime(LocalDateTime.parse(start));
        t.setTimeZone(zone);
        return tasks.save(t);
    }
}

package io.github.todorovtodor.taskplanner.service;

import io.github.todorovtodor.taskplanner.dto.TaskDto;
import io.github.todorovtodor.taskplanner.model.Role;
import io.github.todorovtodor.taskplanner.model.Task;
import io.github.todorovtodor.taskplanner.model.User;
import io.github.todorovtodor.taskplanner.repository.TaskRepository;
import io.github.todorovtodor.taskplanner.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** The outbox in the real database; only the calls to Google are replaced. */
@SpringBootTest
@ActiveProfiles("test")
class CalendarOutboxTest {

    @Autowired CalendarOutbox outbox;
    @Autowired TaskService taskService;
    @Autowired TaskRepository tasks;
    @Autowired UserRepository users;
    @Autowired TransactionTemplate transaction;
    @Autowired JdbcClient jdbc;
    @MockitoBean GoogleCalendarService google;

    private final List<String> titlesSentToGoogle = new ArrayList<>();
    private Runnable duringTheCall = () -> { };
    private User alice;

    @BeforeEach
    void setUp() {
        tasks.deleteAll();
        users.deleteAll();
        alice = new User();
        alice.setUsername("alice");
        alice.setEmail("alice@example.com");
        alice.setRoles(Set.of(Role.USER));
        alice = users.save(alice);

        doAnswer(call -> {
            titlesSentToGoogle.add(call.<Task>getArgument(1).getTitle());
            duringTheCall.run();
            return null;
        }).when(google).saveEvent(eq("alice"), any());
    }

    @Test
    void aTaskReachesGoogleAfterItsTransactionAndOnlyOnce() {
        taskService.create(alice, dto("Dentist"));
        verify(google, never()).saveEvent(any(), any());

        outbox.syncDueEvents();
        outbox.syncDueEvents();

        assertThat(titlesSentToGoogle).containsExactly("Dentist");
        assertThat(pending()).isZero();
    }

    @Test
    void aRolledBackChangeIsNeverSent() {
        transaction.executeWithoutResult(status -> {
            taskService.create(alice, dto("Dentist"));
            assertThat(pending()).isEqualTo(1);
            status.setRollbackOnly();
        });

        assertThat(pending()).isZero();
    }

    @Test
    void aFailedCallIsRepeatedLater() {
        taskService.create(alice, dto("Dentist"));
        duringTheCall = () -> { throw new IllegalStateException("google down"); };
        outbox.syncDueEvents();
        outbox.syncDueEvents(); // not due yet
        assertThat(titlesSentToGoogle).hasSize(1);
        assertThat(pending()).isEqualTo(1);

        duringTheCall = () -> { };
        makeEverythingDue();
        outbox.syncDueEvents();

        assertThat(titlesSentToGoogle).hasSize(2);
        assertThat(pending()).isZero();
    }

    @Test
    void severalChangesBecomeOneCallWithTheLatestState() {
        Long id = taskService.create(alice, dto("Dentist")).getId();
        taskService.update(alice, id, dto("Dentist, bring X-ray"));

        outbox.syncDueEvents();

        assertThat(titlesSentToGoogle).containsExactly("Dentist, bring X-ray");
    }

    @Test
    void aChangeDuringTheCallIsSentToo() {
        Long id = taskService.create(alice, dto("Dentist")).getId();
        duringTheCall = () -> {
            duringTheCall = () -> { };
            taskService.update(alice, id, dto("Moved"));
        };

        outbox.syncDueEvents();

        assertThat(titlesSentToGoogle).containsExactly("Dentist", "Moved");
        assertThat(pending()).isZero();
    }

    @Test
    void theEventOfADeletedTaskIsDeleted() {
        Long id = taskService.create(alice, dto("Dentist")).getId();
        String eventId = tasks.findById(id).orElseThrow().getCalendarEventId();
        outbox.syncDueEvents();

        taskService.delete(alice, id);
        outbox.syncDueEvents();

        verify(google).deleteEvent("alice", eventId);
        assertThat(pending()).isZero();
    }

    @Test
    void afterTenFailuresItWaitsForTheNextChangeOfTheTask() {
        Long id = taskService.create(alice, dto("Dentist")).getId();
        duringTheCall = () -> { throw new IllegalStateException("google down"); };
        for (int i = 0; i < 12; i++) {
            makeEverythingDue();
            outbox.syncDueEvents();
        }
        assertThat(titlesSentToGoogle).hasSize(10);

        duringTheCall = () -> { };
        taskService.update(alice, id, dto("Moved"));
        outbox.syncDueEvents();

        assertThat(titlesSentToGoogle).last().isEqualTo("Moved");
        assertThat(pending()).isZero();
    }

    private int pending() {
        return jdbc.sql("SELECT count(*) FROM calendar_outbox").query(Integer.class).single();
    }

    private void makeEverythingDue() {
        jdbc.sql("UPDATE calendar_outbox SET next_attempt_at = now()").update();
    }

    private static TaskDto dto(String title) {
        TaskDto dto = new TaskDto();
        dto.setTitle(title);
        dto.setStartTime(LocalDateTime.of(2030, 1, 1, 10, 0));
        return dto;
    }
}

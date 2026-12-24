package io.github.todorovtodor.taskplanner.api;

import io.github.todorovtodor.taskplanner.model.Role;
import io.github.todorovtodor.taskplanner.model.Task;
import io.github.todorovtodor.taskplanner.model.User;
import io.github.todorovtodor.taskplanner.repository.TaskRepository;
import io.github.todorovtodor.taskplanner.repository.UserRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Full-stack tests (real security filter chain, PostgreSQL): users must only reach their own data. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TaskApiSecurityTest {

    private static final String PASSWORD = "secret123";
    private static final String TASK_JSON =
            "{\"title\":\"%s\",\"startTime\":\"2030-01-01T10:00:00\",\"endTime\":\"2030-01-01T11:00:00\"}";

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired TaskRepository tasks;
    @Autowired PasswordEncoder encoder;
    @Autowired ObjectMapper json;

    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        tasks.deleteAll();
        users.deleteAll();
        alice = createUser("alice");
        bob = createUser("bob");
    }

    @Test
    void anonymousRequestsAreRejected() throws Exception {
        mvc.perform(get("/api/tasks")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/tasks").param("userId", alice.getId().toString())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/tasks").contentType(MediaType.APPLICATION_JSON).content(TASK_JSON.formatted("x")))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void googleLoginAsksForARefreshToken() throws Exception {
        assertThat(mvc.perform(get("/oauth2/authorization/google")).andReturn().getResponse().getRedirectedUrl())
                .startsWith("https://accounts.google.com/")
                .contains("access_type=offline", "prompt=consent", "client_id=test-client-id", "state=");
    }

    @Test
    void unknownPathsAreDenied() throws Exception {
        assertThat(mvc.perform(get("/test-mail")).andReturn().getResponse().getStatus()).isGreaterThanOrEqualTo(400);
    }

    @Test
    void usersOnlySeeTheirOwnTasks_andUserIdParameterIsIgnored() throws Exception {
        MockHttpSession aliceSession = login("alice");
        MockHttpSession bobSession = login("bob");
        createTask(aliceSession, "alice secret");

        mvc.perform(get("/api/tasks").session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("alice secret"));

        // Bob asks for Alice's tasks explicitly: the old IDOR (?userId=...) must not work any more
        mvc.perform(get("/api/tasks").session(bobSession).param("userId", alice.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void userCannotUpdateOrDeleteSomeoneElsesTask() throws Exception {
        MockHttpSession aliceSession = login("alice");
        MockHttpSession bobSession = login("bob");
        long aliceTaskId = createTask(aliceSession, "alice task");

        mvc.perform(put("/api/tasks/{id}", aliceTaskId).session(bobSession)
                        .contentType(MediaType.APPLICATION_JSON).content(TASK_JSON.formatted("hijacked")))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/tasks/{id}", aliceTaskId).session(bobSession))
                .andExpect(status().isNotFound());

        Task untouched = tasks.findById(aliceTaskId).orElseThrow();
        assertThat(untouched.getTitle()).isEqualTo("alice task");
    }

    @Test
    void ownerCanUpdateAndDeleteOwnTask() throws Exception {
        MockHttpSession aliceSession = login("alice");
        long id = createTask(aliceSession, "old title");

        mvc.perform(put("/api/tasks/{id}", id).session(aliceSession)
                        .contentType(MediaType.APPLICATION_JSON).content(TASK_JSON.formatted("new title")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("new title"));
        mvc.perform(delete("/api/tasks/{id}", id).session(aliceSession)).andExpect(status().isNoContent());
        assertThat(tasks.findById(id)).isEmpty();
    }

    @Test
    void clientCannotOverwriteAnotherTaskByPostingItsId() throws Exception {
        MockHttpSession aliceSession = login("alice");
        MockHttpSession bobSession = login("bob");
        long aliceTaskId = createTask(aliceSession, "alice task");

        String body = "{\"id\":%d,\"title\":\"bob wins\",\"startTime\":\"2030-01-01T10:00:00\",\"endTime\":\"2030-01-01T11:00:00\"}"
                .formatted(aliceTaskId);
        mvc.perform(post("/api/tasks").session(bobSession).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        assertThat(tasks.findById(aliceTaskId).orElseThrow().getTitle()).isEqualTo("alice task");
        assertThat(tasks.count()).isEqualTo(2);
    }

    @Test
    void responsesNeverContainPasswordHashOrOwnerObject() throws Exception {
        MockHttpSession session = login("alice");
        createTask(session, "t");

        String me = mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String list = mvc.perform(get("/api/tasks").session(session)).andReturn().getResponse().getContentAsString();

        assertThat(me).doesNotContain("password").doesNotContain("$2a$");
        assertThat(list).doesNotContain("password").doesNotContain("\"user\"").doesNotContain("providerAccessToken");
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveTheSameAnswer() throws Exception {
        String wrongPassword = loginRaw("alice@example.com", "wrong-password", 401);
        String unknownEmail = loginRaw("ghost@example.com", "wrong-password", 401);
        assertThat(wrongPassword).isEqualTo(unknownEmail);
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        MockHttpSession session = login("alice");
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());

        mvc.perform(post("/api/auth/logout").session(session)).andExpect(status().isOk());

        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
    }

    // ---- helpers ----

    private User createUser(String name) {
        User u = new User();
        u.setUsername(name);
        u.setEmail(name + "@example.com");
        u.setPassword(encoder.encode(PASSWORD));
        u.setRoles(Set.of(Role.USER));
        return users.save(u);
    }

    private MockHttpSession login(String name) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s@example.com\",\"password\":\"%s\"}".formatted(name, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private String loginRaw(String email, String password, int expectedStatus) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(expectedStatus);
        return result.getResponse().getContentAsString();
    }

    private long createTask(MockHttpSession session, String title) throws Exception {
        MvcResult result = mvc.perform(post("/api/tasks").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content(TASK_JSON.formatted(title)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode created = json.readTree(result.getResponse().getContentAsString());
        return created.get("id").asLong();
    }
}

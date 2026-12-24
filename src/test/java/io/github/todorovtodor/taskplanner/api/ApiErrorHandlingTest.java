package io.github.todorovtodor.taskplanner.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import io.github.todorovtodor.taskplanner.repository.TaskRepository;
import io.github.todorovtodor.taskplanner.repository.UserRepository;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Client errors over a real HTTP port. MockMvc skips the servlet container's ERROR dispatch,
 * which is exactly where a wrong security rule turns a 400 into a 401/403.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ApiErrorHandlingTest {

    @Value("${local.server.port}") int port;
    @Autowired UserRepository users;
    @Autowired TaskRepository tasks;

    private final HttpClient http = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();

    @BeforeEach
    void logIn() throws Exception {
        tasks.deleteAll();
        users.deleteAll();
        assertThat(register("alice", "alice@example.com").statusCode()).isEqualTo(201);
        assertThat(post("/api/auth/login", "{\"email\":\"alice@example.com\",\"password\":\"secret123\"}").statusCode())
                .isEqualTo(200);
    }

    @Test
    void malformedJsonIsABadRequest() throws Exception {
        assertClientError(post("/api/tasks", "{bad"), 400);
    }

    @Test
    void malformedJsonOnLoginIsABadRequest() throws Exception {
        assertClientError(post("/api/auth/login", "{bad"), 400);
    }

    @Test
    void unknownEnumValueIsABadRequest() throws Exception {
        assertClientError(post("/api/tasks", "{\"title\":\"x\",\"priority\":\"NOPE\"}"), 400);
    }

    @Test
    void unknownApiPathIsNotFound() throws Exception {
        assertClientError(post("/api/nope", "{}"), 404);
    }

    @Test
    void taskMustEndAfterItStarts() throws Exception {
        HttpResponse<String> response = post("/api/tasks", """
                {"title":"x","startTime":"2030-01-02T10:00:00","endTime":"2030-01-01T10:00:00"}""");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).isEqualTo("{\"message\":\"End time must be after start time\"}");
    }

    @Test
    void unknownTimeZoneIsRejected() throws Exception {
        assertClientError(post("/api/tasks", """
                {"title":"x","startTime":"2030-01-01T10:00:00","timeZone":"Mars/Base"}"""), 400);
    }

    @Test
    void emailIsUniqueRegardlessOfCase() throws Exception {
        assertClientError(register("alice2", "ALICE@example.com"), 400);
    }

    @Test
    void loginIgnoresEmailCase() throws Exception {
        assertThat(post("/api/auth/login", "{\"email\":\"Alice@Example.com\",\"password\":\"secret123\"}").statusCode())
                .isEqualTo(200);
    }

    private void assertClientError(HttpResponse<String> response, int status) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.body()).contains("\"message\"");
    }

    private HttpResponse<String> register(String username, String email) throws Exception {
        return post("/api/auth/register",
                "{\"username\":\"%s\",\"email\":\"%s\",\"password\":\"secret123\"}".formatted(username, email));
    }

    private HttpResponse<String> post(String path, String json) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString());
    }
}

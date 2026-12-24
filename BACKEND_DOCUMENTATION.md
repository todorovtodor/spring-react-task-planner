# Task Planner Backend Documentation

Spring Boot 4.2 REST API (Java 17). Endpoint reference: [API_DOCUMENTATION.md](API_DOCUMENTATION.md). Login flows: [AUTHENTICATION.md](AUTHENTICATION.md). Setup: [README.md](README.md).

## Architecture

```
┌────────────────────────────┐
│ Controllers                │  HTTP, validation (@Valid), DTOs, who is the caller (Principal)
├────────────────────────────┤
│ Services                   │  business rules, ownership checks, Google Calendar sync, e-mail
├────────────────────────────┤
│ Repositories (Spring Data) │  JPA queries
├────────────────────────────┤
│ PostgreSQL                 │
└────────────────────────────┘
```

Patterns: layered architecture, repository pattern, DTO + MapStruct mapper, constructor-based dependency injection, a central `@RestControllerAdvice` for error responses.

## Technology stack

| Component | Technology |
|-----------|-----------|
| Language / framework | Java 17, Spring Boot 4.2 |
| Security | Spring Security 7 (sessions), OAuth2 client / OIDC |
| Persistence | Spring Data JPA, Hibernate, Flyway, PostgreSQL |
| Mapping / validation | MapStruct 1.6, Jakarta Bean Validation |
| API docs | springdoc-openapi 3 (Swagger UI) |
| HTTP client | Spring `RestClient` (Google Calendar) |
| E-mail | Spring Mail (SMTP) |
| Tests | JUnit 5, Mockito, AssertJ, MockMvc, Testcontainers |
| Build / run | Maven, Docker Compose |

## Project structure

```
src/main/java/io/github/todorovtodor/taskplanner
├── TaskPlannerApplication.java
├── config/
│   ├── SecurityConfig.java                     filter chain, CORS, OAuth2 login, logout
│   ├── OAuth2ClientConfig.java                 token storage and refresh
│   └── OpenAPIConfig.java                      Swagger metadata
├── controller/
│   ├── AuthApiController.java                  /api/auth/*  register, login, me, profile, change-password
│   ├── TaskAPIController.java                  /api/tasks/* CRUD for the logged-in user
│   ├── SettingsController.java                 /api/settings/*  theme
│   └── ApiExceptionHandler.java                JSON errors (400 / 404 / 409)
├── service/
│   ├── UserService.java                        registration, lookups, password changes
│   ├── TaskService.java                        user-scoped task operations + calendar sync
│   ├── CalendarOutbox.java                     changed events waiting for Google, sync job with retries
│   ├── GoogleCalendarService.java              Calendar API calls
│   ├── ReminderService.java                    reminder e-mails
│   ├── MyUserDetailsService.java               Spring Security user loading (username or e-mail)
│   ├── OAuth2UserService.java                  decides which local account a Google login belongs to
│   └── CustomOidcUserService.java              OIDC user loading (Google)
├── repository/   UserRepository, TaskRepository
├── model/        User, Task, Role, Priority, Theme, AuthProvider
├── dto/          LoginRequest, RegisterRequest, TaskDto
└── mapper/       TaskMapper
```

## Database schema

Owned by Flyway (`src/main/resources/db/migration`); Hibernate only validates it (`ddl-auto=validate`). Diagram: [er.puml](er.puml).

| Migration | Content |
|-----------|---------|
| `V1__baseline.sql` | `users`, `user_roles`, `task` |
| `V2__account_uniqueness_and_oauth2_tokens.sql` | unique indexes on `lower(email)` and `provider_id`, index on `task.user_id`, table `oauth2_authorized_client`; drops the `provider_*` token columns of `users` |

A non-empty database without a Flyway history is baselined at version 1 and continues with V2.

**`users`**

| Column | Type | Notes |
|--------|------|-------|
| id | BIGINT | PK, identity |
| username | VARCHAR(255) | unique, not null |
| email | VARCHAR(255) | not null, unique ignoring case |
| password | VARCHAR(255) | BCrypt hash, null for Google-only accounts |
| theme | VARCHAR(255) | `LIGHT` / `DARK`, not null |
| auth_provider | VARCHAR(255) | `LOCAL` / `GOOGLE`, not null |
| provider_id | VARCHAR(255) | Google `sub`, unique |
| created_date | TIMESTAMP | set on insert |

**`user_roles`**: `user_id` (FK → users, not null), `role` (`USER`, `ADMIN`).

**`task`**

| Column | Type | Notes |
|--------|------|-------|
| id | BIGINT | PK, identity |
| user_id | BIGINT | FK → users, not null (owner) |
| title | VARCHAR(255) | |
| completed | BOOLEAN | not null |
| priority | VARCHAR(255) | `LOW` / `MEDIUM` / `HIGH` |
| start_time, end_time | TIMESTAMP | local date-time |
| time_zone | VARCHAR(255) | IANA zone, e.g. `Europe/Sofia` |
| calendar_event_id | VARCHAR(255) | id of the mirrored Google Calendar event, chosen by the app; indexed |

**`calendar_outbox`**: events that Google does not know the latest state of yet.

| Column | Type | Notes |
|--------|------|-------|
| event_id | VARCHAR(255) | PK, so there is one entry per event |
| user_id | BIGINT | FK → users, not null, `ON DELETE CASCADE` |
| version | BIGINT | raised by every change; a sync deletes the entry only if it is unchanged |
| attempts | INT | reset by every change; no more attempts after 10 |
| next_attempt_at | TIMESTAMPTZ | set when the entry is claimed: 1, 2, 4... minutes later |

**`oauth2_authorized_client`**: Spring Security's token table. Primary key (`client_registration_id`, `principal_name`); `principal_name` references `users.username` with `ON UPDATE CASCADE ON DELETE CASCADE`. It holds the access token (type, value, issued and expiry time, scopes), the refresh token (value, issued time) and `created_at`.

## Security

Configured in `SecurityConfig`:

| Concern | Decision |
|---------|----------|
| Authentication | Server-side session (`JSESSIONID`, HttpOnly, SameSite=Lax). Local login stores the `SecurityContext` in the session; Google login uses Spring's OAuth2 login. |
| Authorization | `/api/auth/login`, `/api/auth/register`, `/oauth2/**`, `/login/**` are public; `/api/**` and Swagger need a session; everything else is denied. |
| Ownership | The controller takes the caller from `Principal`; `TaskService` loads a task only if `task.user.id == caller.id`, otherwise reports "not found". |
| Passwords | BCrypt. Login failures give one generic message; the session id is rotated on login. |
| Output | Entities are not returned from the API (DTOs / maps only); the password hash also carries `@JsonIgnore`. |
| Input | `@Valid` on register, login, task and theme bodies; profile and password changes are checked in the controller; `TaskMapper` ignores `id`, `user`, `calendarEventId` from clients. |
| CORS | Only `APP_FRONTEND_URL`, with credentials. |
| CSRF | Disabled on purpose: SameSite=Lax cookie plus JSON-only mutating endpoints (which need a CORS preflight). Re-enable if form posts or `SameSite=None` are introduced. |
| Secrets | From environment variables only (see `.env.example`). |

Regression tests: `src/test/java/io/github/todorovtodor/taskplanner/api/TaskApiSecurityTest.java`.

## Services

- **UserService** - registers users (unique username and e-mail, the latter ignoring case, BCrypt, welcome e-mail), password verification/updates, `getByUsername` for the current session user.
- **TaskService** - the only place that touches tasks for controllers: `findAllForUser`, `create`, `update`, `delete`, all scoped to a user. An update also changes the time zone, creates the calendar event if there is none yet and removes it when the start time is cleared. A change that matters to the calendar adds an entry to the outbox in the same transaction.
- **CalendarOutbox** - transactional outbox (see [README.md](README.md#reliable-calendar-sync)). Every 5 seconds (`app.calendar-sync-interval`) it sends the due events: the current state of the task, or a delete if no task has that event id any more. Failures are logged and repeated.
- **GoogleCalendarService** - saves (`PUT`, or `POST` if the event does not exist yet) and deletes events on the primary calendar through `RestClient` (2 s connect, 5 s read timeout); the token comes from `OAuth2AuthorizedClientManager`, which refreshes it when expired.
- **ReminderService** - cron `0 0 * * * *` (hourly): picks each open task during the 19:00 hour of the evening before, by the clock of the task's own time zone (UTC if unusable), and sends one e-mail per user per run.
- **OAuth2UserService / CustomOidcUserService** - turn a Google identity into a local `User` (see [account linking](AUTHENTICATION.md#account-linking)) and expose the local username as the principal name.

## Configuration

`src/main/resources/application.properties` reads everything sensitive from the environment:

| Property | Env variable | Default |
|----------|--------------|---------|
| `spring.datasource.url` | `DB_URL` | `jdbc:postgresql://localhost:5432/todo_db` |
| `spring.datasource.username` | `DB_USERNAME` | `postgres` |
| `spring.datasource.password` | `DB_PASSWORD` | empty |
| `...registration.google.client-id` / `client-secret` | `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` | `not-configured` (optional, only Google login needs them) |
| `spring.mail.username` / `password` | `MAIL_USERNAME` / `MAIL_PASSWORD` | empty (e-mails fail softly) |
| `app.frontend-url` | `APP_FRONTEND_URL` | `http://localhost:5173` |

Use a Gmail *app password* for SMTP, never the account password, and never commit it.

## Testing

```bash
mvn test                              # everything
mvn test -Dtest=TaskApiSecurityTest   # one class
```

| Test class | Kind | Covers |
|------------|------|--------|
| `api/TaskApiSecurityTest` | integration (MockMvc, real filter chain) | anonymous access, unknown paths, cross-user read/update/delete, `userId` parameter ignored, id injection via POST, no secrets in responses, generic login errors, logout, refresh token requested from Google |
| `api/ApiErrorHandlingTest` | integration (HTTP on a random port) | malformed JSON, unknown enum values and paths, task validation, e-mail case |
| `service/GoogleTokenStorageTest` | integration | refreshing and storing an expired token, tokens following a username change |
| `service/OAuth2UserServiceTest` | integration | account creation and linking rules |
| `service/ReminderServiceTest` | integration | reminder time per time zone, grouping, mail failures |
| `service/TaskServiceTest` | unit | ownership checks, defaults, calendar sync rules |
| `service/CalendarOutboxTest` | integration | rollback, retry, giving up, collapsed changes, a change during the call, deleted tasks |
| `service/UserServiceTest` | unit | registration |
| `service/MyUserdetailsServiceTest` | unit | Spring Security user loading |
| `service/GoogleCalendarServiceTest` | unit | save/delete requests, missing and deleted events, skipped users |

Integration tests use the `test` profile (`src/test/resources/application-test.properties`): a real PostgreSQL started by Testcontainers (Docker needed) and dummy OAuth credentials. Without Docker, set `TEST_DB_URL`, `TEST_DB_USERNAME` and `TEST_DB_PASSWORD` to an empty throwaway database; the tests delete all its rows.

## Running

See [README.md](README.md#getting-started). Short version:

```bash
docker compose up --build     # everything, UI on :5173
```

or with a local PostgreSQL:

```bash
export DB_PASSWORD=...
mvn spring-boot:run          # API on :8080
cd frontend && npm install && npm run dev   # UI on :5173
```

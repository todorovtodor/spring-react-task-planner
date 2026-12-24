# Task Planner

A full-stack task manager: a **Spring Boot 4 REST API** with session-based security, **Google sign-in (OAuth2/OIDC)** and **Google Calendar sync**, plus a **React (Vite)** single-page frontend.

![CI](https://github.com/todorovtodor/spring-react-task-planner/actions/workflows/ci.yml/badge.svg)

![Task list with a 24-hour strip for each day](docs/tasks-light.png)

<details>
<summary>Dark theme and phone</summary>

<img src="docs/tasks-dark.png" alt="The same list in the dark theme" width="640"> <img src="docs/tasks-phone.png" alt="The same list on a phone" width="220">

</details>

## Features

- Register / log in with e-mail + password (BCrypt) or **Sign in with Google**
- Create, edit, complete and delete tasks with start/end time and time zone
- Every day is drawn as a **24-hour strip**: tasks are blocks in the colour of their priority, overlapping tasks get their own lanes, a line marks the current time
- Tasks with a start time are **synced to the user's Google Calendar** (create, update, delete) once Google is connected
- **E-mail reminder** at 19:00 the evening before, in the task's own time zone; welcome e-mail on registration
- Profile page (username, e-mail, change password, connect Google Calendar), light/dark theme
- Interactive API docs (Swagger UI) for logged-in users

## Tech stack

| Layer | Technology |
|-------|------------|
| Backend | Java 17, Spring Boot 4.2, Spring Security 7 (session + OAuth2 client), Spring Data JPA / Hibernate, MapStruct 1.6, Bean Validation, springdoc 3 |
| Database | PostgreSQL, schema managed by Flyway |
| Frontend | React 18, React Router 7, Vite 6 |
| Integrations | Google OAuth2 / OpenID Connect, Google Calendar API v3, SMTP (Gmail) |
| Quality | JUnit 5, Mockito, AssertJ, MockMvc, Testcontainers, GitHub Actions CI (backend, frontend and Docker jobs) |
| Run | Docker Compose (PostgreSQL, backend, nginx) |

## Architecture

```mermaid
flowchart LR
    Browser["React SPA<br/>(nginx or Vite, :5173)"] -- "/api, /oauth2, /login/oauth2 (proxy)" --> API
    subgraph Backend ["Spring Boot (:8080)"]
        API["Controllers<br/>Auth / Task / Settings"] --> Services["Services<br/>User / Task / Reminder / GoogleCalendar"]
        Services --> Repos["JPA repositories"]
    end
    Repos --> DB[("PostgreSQL")]
    Services -- "OAuth2 tokens" --> DB
    Services -- "events" --> GCal["Google Calendar API"]
    Browser -- "OAuth2 login" --> Google["Google accounts"]
    Services -- "reminders" --> SMTP["SMTP"]
```

Layers: **controller** (HTTP, validation, DTOs) → **service** (business rules, ownership checks, calendar sync) → **repository** (Spring Data JPA). More detail in [BACKEND_DOCUMENTATION.md](BACKEND_DOCUMENTATION.md); diagrams as PlantUML: [architecture.puml](architecture.puml), [usecase.puml](usecase.puml), [er.puml](er.puml).

## Security design

- Identity lives **only in the server session** (`JSESSIONID`, HttpOnly, SameSite=Lax). The API never trusts a user id sent by the client; the owner of a task always comes from the session.
- Everything under `/api/**` requires authentication except `POST /api/auth/login` and `POST /api/auth/register`; all other paths are denied.
- A task owned by someone else is answered with `404`, so its existence is not revealed.
- API responses use DTOs or plain maps; the password hash and OAuth tokens are never serialized.
- A Google login never takes over an existing account by e-mail; Google is connected to it only from its own session.
- Login ignores e-mail case and its errors are generic ("Invalid email or password"); the session id is rotated on login.
- Secrets (DB password, Google client secret, SMTP password) come from environment variables, see [.env.example](.env.example).
- Integration tests ([TaskApiSecurityTest](src/test/java/io/github/todorovtodor/taskplanner/api/TaskApiSecurityTest.java)) check that user A cannot read, change or delete user B's tasks.

See [AUTHENTICATION.md](AUTHENTICATION.md) for the login flows.

## Getting started

### Quickest way: Docker Compose

Only Docker is needed.

```bash
docker compose up --build
```

Open http://localhost:5173. nginx serves the app and proxies to the backend, which is also published on http://localhost:8080 because Google redirects there. PostgreSQL data is kept in a Docker volume.

Google login, Calendar sync and e-mails are optional: copy [.env.example](.env.example) to `.env` and fill in the values (see [Google OAuth client](#google-oauth-client)). Compose reads the file by itself.

### Manual way

Prerequisites: Java 17, Maven 3.9+, Node 20+, PostgreSQL 14+.

1. Create the database. Flyway creates and updates the tables on start-up; Hibernate only validates them.

```sql
CREATE DATABASE todo_db;
```

A database whose tables were created by Hibernate, without Flyway, is baselined at version 1 automatically. Its Google users have to sign in with Google once more, because the tokens moved to a new table.

2. Export the variables and start the backend, e.g. in PowerShell:

```powershell
$env:DB_USERNAME="postgres"; $env:DB_PASSWORD="your-password"
mvn spring-boot:run
```

or in bash:

```bash
export DB_USERNAME=postgres DB_PASSWORD=your-password
mvn spring-boot:run
```

3. Start the frontend:

```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. The Vite dev server proxies `/api`, `/oauth2` and `/login/oauth2` to the backend, so the browser talks to a single origin and the session cookie just works.

Swagger UI (after logging in): http://localhost:8080/swagger-ui.html

### Google OAuth client

Needed only for Google login and Calendar sync. In Google Cloud Console create an OAuth client of type *Web application*, enable the **Google Calendar API**, add this authorized redirect URI, and set `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET`:

```
http://localhost:8080/login/oauth2/code/google
```

### Environment variables

| Variable | Default | Purpose |
|----------|---------|---------|
| `DB_URL` | `jdbc:postgresql://localhost:5432/todo_db` | JDBC URL (fixed in Docker Compose) |
| `DB_USERNAME` / `DB_PASSWORD` | `postgres` / *(empty; `postgres` in Compose)* | Database login (Compose uses only the password) |
| `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` | `not-configured` | Google OAuth client (optional) |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | *(empty)* | SMTP login for welcome and reminder e-mails (optional) |
| `APP_FRONTEND_URL` | `http://localhost:5173` | Frontend origin for CORS and the post-login redirect (not passed through by Compose) |

## Tests

```bash
mvn test
```

The suite has unit tests for the services and integration tests that boot the whole application on a real PostgreSQL with the real security filter chain. Testcontainers starts the database, so Docker must be running. Without Docker, set `TEST_DB_URL`, `TEST_DB_USERNAME` and `TEST_DB_PASSWORD` to an **empty throwaway database**: the tests delete all its rows.

The frontend's date and day-strip logic has its own tests: `npm test` in `frontend/`.

## Project structure

```
src/main/java/io/github/todorovtodor/taskplanner
├── config/       SecurityConfig, OAuth2ClientConfig, OpenAPIConfig
├── controller/   AuthApiController, TaskAPIController, SettingsController, ApiExceptionHandler
├── service/      UserService, TaskService, GoogleCalendarService, ReminderService, Google login services
├── repository/   UserRepository, TaskRepository
├── model/        User, Task, enums (Role, Priority, Theme, AuthProvider)
├── dto/          request/response objects
└── mapper/       MapStruct TaskMapper
src/main/resources/db/migration   Flyway migrations
frontend/         React app (pages, components, Vite config, nginx config, Dockerfile)
docker-compose.yml, Dockerfile
```

## Documentation

| File | Content |
|------|---------|
| [API_DOCUMENTATION.md](API_DOCUMENTATION.md) | Endpoints, payloads, error format, Google flows |
| [BACKEND_DOCUMENTATION.md](BACKEND_DOCUMENTATION.md) | Architecture, data model, services, configuration |
| [AUTHENTICATION.md](AUTHENTICATION.md) | Local and Google login, account linking, sessions |

## Known limitations

- Google access and refresh tokens are stored in the database unencrypted.
- No rate limiting on `/api/auth/login`.
- Local e-mail addresses are not verified.
- The `ADMIN` role exists but has no admin features (see [usecase.puml](usecase.puml)).
- Google Calendar calls run synchronously inside the request; a failed call is only logged and is not retried until the task's title or time is edited.
- Reminders assume a single backend instance and are skipped if the application is down at that hour.

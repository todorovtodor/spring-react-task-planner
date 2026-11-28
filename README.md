# TodoApp

A full-stack task manager: a **Spring Boot 3 REST API** with session-based security, **Google sign-in (OAuth2/OIDC)** and **Google Calendar sync**, plus a **React (Vite)** single-page frontend. Course project (Java).

![CI](https://github.com/todorovtodor/spring-react-task-planner/actions/workflows/ci.yml/badge.svg)

## Features

- Register / log in with e-mail + password (BCrypt) or **Sign in with Google**
- Create, edit, complete and delete tasks with start/end time and time zone
- Every task is **synced to the user's Google Calendar** (create, update, delete) when they signed in with Google
- Daily **e-mail reminder** (19:00) for tomorrow's tasks, welcome e-mail on registration
- Profile page (username, e-mail, change password), light/dark theme
- Interactive API docs (Swagger UI) for logged-in users

## Tech stack

| Layer | Technology |
|-------|------------|
| Backend | Java 17, Spring Boot 3.2, Spring Security 6 (session + OAuth2 client), Spring Data JPA / Hibernate, MapStruct, Bean Validation |
| Database | PostgreSQL (H2 in-memory for tests) |
| Frontend | React 18, React Router, Vite |
| Integrations | Google OAuth2 / OpenID Connect, Google Calendar API v3, SMTP (Gmail) |
| Quality | JUnit 5, Mockito, AssertJ, MockMvc integration tests, GitHub Actions CI |

## Architecture

```mermaid
flowchart LR
    Browser["React SPA<br/>(Vite, :5173)"] -- "/api, /oauth2 (proxy)" --> API
    subgraph Backend ["Spring Boot (:8080)"]
        API["Controllers<br/>Auth / Task / Settings"] --> Services["Services<br/>User / Task / Reminder / GoogleCalendar"]
        Services --> Repos["JPA repositories"]
    end
    Repos --> DB[("PostgreSQL")]
    Services -- "events" --> GCal["Google Calendar API"]
    Browser -- "OAuth2 login" --> Google["Google accounts"]
    Services -- "reminders" --> SMTP["SMTP"]
```

Layers: **controller** (HTTP, validation, DTOs) → **service** (business rules, ownership checks, calendar sync) → **repository** (Spring Data JPA). More detail in [BACKEND_DOCUMENTATION.md](BACKEND_DOCUMENTATION.md); diagrams as PlantUML: [architecture.puml](architecture.puml), [usecase.puml](usecase.puml), [er.puml](er.puml).

## Security design

- Identity lives **only in the server session** (`JSESSIONID`, HttpOnly, SameSite=Lax). The API never trusts a user id sent by the client; the owner of a task always comes from the session.
- Everything under `/api/**` requires authentication except `POST /api/auth/login` and `POST /api/auth/register`; all other paths are denied.
- A task owned by someone else is answered with `404`, so its existence is not revealed.
- API responses use DTOs; password hash and OAuth tokens are never serialized.
- Login errors are generic ("Invalid email or password"); the session id is rotated on login.
- Secrets (DB password, Google client secret, SMTP password) come from environment variables, see [.env.example](.env.example).
- Integration tests ([TaskApiSecurityTest](src/test/java/com/example/todoapp/api/TaskApiSecurityTest.java)) prove that user A cannot read, change or delete user B's tasks.

See [AUTHENTICATION.md](AUTHENTICATION.md) for the login flows.

## Getting started

### Prerequisites

Java 17, Maven 3.9+, Node 18+, PostgreSQL 14+, and (for Google features) a Google Cloud OAuth client.

### 1. Database

```sql
CREATE DATABASE todo_db;
```

Tables are created by Hibernate (`spring.jpa.hibernate.ddl-auto=update`, fine for development).

### 2. Google OAuth client (optional but needed for Google login and Calendar)

In Google Cloud Console create an OAuth client of type *Web application*, enable the **Google Calendar API**, and add this authorized redirect URI:

```
http://localhost:8080/login/oauth2/code/google
```

### 3. Configure and run the backend

The OAuth client id/secret are required at startup (Spring validates the Google registration). Copy [.env.example](.env.example), fill it in, and export the variables, e.g. in PowerShell:

```powershell
$env:DB_USERNAME="postgres"; $env:DB_PASSWORD="your-password"
$env:GOOGLE_CLIENT_ID="..."; $env:GOOGLE_CLIENT_SECRET="..."
mvn spring-boot:run
```

or in bash:

```bash
export DB_USERNAME=postgres DB_PASSWORD=your-password GOOGLE_CLIENT_ID=... GOOGLE_CLIENT_SECRET=...
mvn spring-boot:run
```

| Variable | Default | Purpose |
|----------|---------|---------|
| `DB_URL` | `jdbc:postgresql://localhost:5432/todo_db` | JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `postgres` / *(empty)* | Database login |
| `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` | *(required)* | Google OAuth client |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | *(empty)* | SMTP login for welcome and reminder e-mails (optional) |
| `APP_FRONTEND_URL` | `http://localhost:5173` | Frontend origin (CORS and post-login redirect) |

### 4. Run the frontend

```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. The Vite dev server proxies `/api` and `/oauth2` to the backend, so the browser talks to a single origin and the session cookie just works.

Swagger UI (after logging in): http://localhost:8080/swagger-ui.html

## Tests

```bash
mvn test
```

The suite contains unit tests for the services and MockMvc integration tests that boot the whole application on an in-memory H2 database with the real security filter chain.

## Project structure

```
src/main/java/com/example/todoapp
├── config/       SecurityConfig, OAuth2 authorization request customisation, OpenAPI
├── controller/   AuthApiController, TaskAPIController, SettingsController, ApiExceptionHandler
├── service/      UserService, TaskService, GoogleCalendarService, ReminderService, OAuth2 user services
├── repository/   UserRepository, TaskRepository
├── model/        User, Task, enums (Role, Priority, Theme, AuthProvider)
├── dto/          request/response objects
└── mapper/       MapStruct TaskMapper
frontend/         React app (pages, components, Vite config)
database/sql/     reference SQL scripts (audit trigger, views, subtasks) - not applied automatically
```

## Documentation

| File | Content |
|------|---------|
| [API_DOCUMENTATION.md](API_DOCUMENTATION.md) | Endpoints, payloads, error format, Google flows |
| [BACKEND_DOCUMENTATION.md](BACKEND_DOCUMENTATION.md) | Architecture, data model, services, configuration |
| [AUTHENTICATION.md](AUTHENTICATION.md) | Local and Google login, sessions |

## Known limitations / ideas

- Schema is generated by Hibernate; a real deployment should use Flyway migrations (`database/sql` holds the course's reference scripts, which are not wired in).
- Linking a Google login to an existing local account is done by e-mail; local e-mail addresses are not verified yet.
- Google access/refresh tokens are stored in the database unencrypted.
- No rate limiting on `/api/auth/login`.
- The `ADMIN` role exists but has no admin features yet (see [usecase.puml](usecase.puml)).

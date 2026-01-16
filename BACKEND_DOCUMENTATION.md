# TodoApp Backend Documentation

## Table of Contents
1. [Architecture Overview](#architecture-overview)
2. [Technology Stack](#technology-stack)
3. [Project Structure](#project-structure)
4. [Database Schema](#database-schema)
5. [Security & Authentication](#security--authentication)
6. [Core Services](#core-services)
7. [Controllers & Endpoints](#controllers--endpoints)
8. [Scheduled Tasks](#scheduled-tasks)
9. [External Integrations](#external-integrations)
10. [Testing](#testing)
11. [Configuration](#configuration)
12. [Running the Application](#running-the-application)

---

## Architecture Overview

The backend is a **Spring Boot 3.2.5** REST API application following a layered architecture:

```
┌─────────────────────────────────────┐
│         Controllers                 │  ← REST endpoints, request/response handling
├─────────────────────────────────────┤
│           Services                  │  ← Business logic, transactions
├─────────────────────────────────────┤
│         Repositories                │  ← Data access (JPA)
├─────────────────────────────────────┤
│          Database                   │  ← PostgreSQL
└─────────────────────────────────────┘
```

**Design Patterns**:
- **Repository Pattern**: JPA repositories abstract database operations
- **Service Layer**: Business logic separated from controllers
- **DTO Pattern**: Data Transfer Objects for API requests/responses
- **Dependency Injection**: Spring's IoC container manages all beans

---

## Technology Stack

| Component | Technology | Version |
|-----------|-----------|---------|
| **Language** | Java | 17 |
| **Framework** | Spring Boot | 3.2.5 |
| **Security** | Spring Security + OAuth2 | 6.x |
| **Database** | PostgreSQL | Latest |
| **ORM** | Hibernate (JPA) | 6.x |
| **Build Tool** | Maven | 3.x |
| **Email** | JavaMail + Spring Mail | - |
| **Testing** | JUnit 5 + Mockito | - |
| **API Documentation** | SpringDoc OpenAPI | 2.5.0 |

**Key Dependencies** (from `pom.xml`):
```xml
spring-boot-starter-web          (REST APIs)
spring-boot-starter-data-jpa     (Database access)
spring-boot-starter-security     (Authentication/Authorization)
spring-boot-starter-oauth2-client (OAuth2 login)
spring-boot-starter-mail         (Email notifications)
postgresql                       (Database driver)
mapstruct                        (DTO mapping)
```

---

## Project Structure

```
src/main/java/com/example/todoapp/
│
├── TodoappApplication.java              # Main entry point
│
├── config/                               # Configuration classes
│   ├── SecurityConfig.java              # Security, CORS, OAuth2 setup
│   ├── OpenAPIConfig.java               # Swagger/OpenAPI config
│   ├── CustomOAuth2UserService.java     # OAuth2 user loading
│   ├── CustomOidcUserService.java       # OIDC user loading
│   ├── OAuth2DebugFilter.java           # OAuth2 debug logging
│   └── CustomAuthorizationRequestResolver.java
│
├── controller/                           # REST API endpoints
│   ├── AuthApiController.java           # /api/auth/* (login, register, profile)
│   ├── TaskAPIController.java           # /api/tasks/* (CRUD operations)
│   ├── OAuth2Controller.java            # /api/oauth2/* (OAuth user info)
│   ├── TestMailController.java          # /test-mail (email testing)
│   └── HomeController.java              # / (welcome page)
│
├── service/                              # Business logic layer
│   ├── UserService.java                 # User management
│   ├── MyUserDetailsService.java        # Spring Security UserDetailsService
│   ├── TaskService.java                 # Task CRUD operations
│   ├── ReminderService.java             # Scheduled email reminders
│   ├── OAuth2UserService.java           # OAuth2 user processing
│   ├── CustomOAuth2UserService.java     # OAuth2 user loading
│   ├── CustomOidcUserService.java       # OIDC user loading
│   └── GoogleCalendarService.java       # Google Calendar API integration
│
├── repository/                           # Data access layer
│   ├── UserRepository.java              # User entity queries
│   └── TaskRepository.java              # Task entity queries
│
├── model/                                # JPA entities
│   ├── User.java                        # User entity
│   ├── Task.java                        # Task entity
│   ├── Role.java                        # Enum: USER, ADMIN
│   ├── Priority.java                    # Enum: LOW, MEDIUM, HIGH
│   ├── Theme.java                       # Enum: LIGHT, DARK
│   └── AuthProvider.java                # Enum: LOCAL, GOOGLE
│
├── dto/                                  # Data Transfer Objects
│   ├── LoginRequest.java                # Login payload
│   ├── RegisterRequest.java             # Registration payload
│   ├── TaskDto.java                     # Task API payload
│   └── RegistrationDto.java             # Registration response
│
└── mapper/
    └── TaskMapper.java                   # MapStruct: Task ↔ TaskDto

src/main/resources/
├── application.properties                # App configuration
└── db/migration/                         # Flyway/manual SQL migrations
    ├── V2__task_audit_and_views_and_subtasks.sql
    ├── V3__oauth2_facebook_support.sql
    ├── V4__extend_oauth2_token_columns.sql
    ├── V5__add_start_end_time_to_tasks.sql
    └── V6__add_timezone_to_tasks.sql
```

---

## Database Schema

**Database**: PostgreSQL (`todo_db`)

### Tables

#### `users`
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | PRIMARY KEY |
| username | VARCHAR | UNIQUE, NOT NULL |
| email | VARCHAR | NOT NULL |
| password | VARCHAR | NULLABLE (for OAuth users) |
| theme | VARCHAR | NOT NULL (default: LIGHT) |
| auth_provider | VARCHAR | NOT NULL (default: LOCAL) |
| provider_id | VARCHAR | NULLABLE |
| provider_access_token | VARCHAR(2000) | NULLABLE |
| provider_refresh_token | VARCHAR(2000) | NULLABLE |
| provider_token_expiry | TIMESTAMP | NULLABLE |
| created_date | TIMESTAMP | NOT NULL |

#### `tasks`
| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | PRIMARY KEY |
| user_id | BIGINT | FOREIGN KEY → users(id) |
| title | VARCHAR | NOT NULL |
| description | TEXT | NULLABLE |
| completed | BOOLEAN | NOT NULL (default: false) |
| priority | VARCHAR | NOT NULL (default: MEDIUM) |
| start_time | TIMESTAMP | NULLABLE |
| end_time | TIMESTAMP | NULLABLE |
| time_zone | VARCHAR | NULLABLE |
| calendar_event_id | VARCHAR | NULLABLE |
| created_at | TIMESTAMP | NOT NULL |
| updated_at | TIMESTAMP | NOT NULL |

#### `user_roles`
| Column | Type | Constraints |
|--------|------|-------------|
| user_id | BIGINT | FOREIGN KEY → users(id) |
| role | VARCHAR | NOT NULL (USER, ADMIN) |

**Indexes**:
- `users.username` (unique)
- `users.email`
- `tasks.user_id`
- `tasks.start_time` (for reminder queries)

---

## Security & Authentication

### Authentication Methods

1. **Local Authentication** (Email + Password)
   - Credentials stored in `users` table
   - Passwords hashed with **BCrypt**
   - Session-based (JSESSIONID cookie)

2. **OAuth2 Login** (Google)
   - Authorization Code flow
   - Scopes: `openid`, `profile`, `email`, `calendar`
   - Tokens stored in `provider_access_token` / `provider_refresh_token`

### Security Configuration (`SecurityConfig.java`)

```java
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {
    // CORS: Allow localhost:5173 (React frontend)
    // CSRF: Disabled for REST APIs
    // Session: Cookie-based (SameSite=Lax)
    
    // Public endpoints:
    //   - /api/auth/register
    //   - /api/auth/login
    //   - /login/oauth2/code/*
    //   - /test-mail
    
    // Protected endpoints:
    //   - /api/tasks/**
    //   - /api/auth/me
    //   - /api/auth/profile
}
```

### User Roles
- **USER**: Default role for all registered users
- **ADMIN**: Extended privileges (not currently enforced)

### Password Security
- BCrypt algorithm (cost factor: 10)
- Salted and hashed via `PasswordEncoder`

---

## Core Services

### 1. UserService
**Location**: `com.example.todoapp.service.UserService`

**Responsibilities**:
- User registration (with password hashing)
- Email validation (unique constraint)
- User lookup by username/email
- Profile updates

**Key Methods**:
```java
User register(String username, String email, String password)
Optional<User> findByEmail(String email)
Optional<User> findByUsername(String username)
User save(User user)
```

### 2. TaskService
**Location**: `com.example.todoapp.service.TaskService`

**Responsibilities**:
- Task CRUD operations
- Ownership validation (users can only access their own tasks)
- Google Calendar event creation/update/deletion
- Priority and completion status management

**Key Methods**:
```java
List<Task> getTasksByUser(User user)
Task createTask(User user, TaskDto dto)
Task updateTask(Long taskId, User user, TaskDto dto)
void deleteTask(Long taskId, User user)
Task toggleComplete(Long taskId, User user)
```

**Integration**: Automatically syncs with Google Calendar when `startTime` is present.

### 3. ReminderService
**Location**: `com.example.todoapp.service.ReminderService`

**Responsibilities**:
- Send email reminders for tasks due tomorrow
- Group tasks by user (one email per user)
- Run daily at **19:00 server time**

**Schedule**: `@Scheduled(cron = "0 0 19 * * *")`

**Email Format**:
```
Subject: Reminders: 2 task(s) due tomorrow

Hello alice!

You have 2 task(s) due on 2026-01-17:
 - Buy groceries at 09:00
 - Team meeting at 14:30

— To-Do App
```

**Key Methods**:
```java
@Scheduled(cron = "0 0 19 * * *")
void scheduleReminders()
void reminderTransactional() // Business logic
```

### 4. OAuth2UserService
**Location**: `com.example.todoapp.service.OAuth2UserService`

**Responsibilities**:
- Process OAuth2 user attributes (Google, Facebook)
- Merge or create user accounts
- Extract email, name, provider ID
- Assign default roles

**Key Methods**:
```java
User processOAuth2User(String registrationId, OAuth2User oAuth2User)
```

**Flow**:
1. Extract email from OAuth attributes
2. Check if user exists by email
3. If exists: update provider info; if not: create new user
4. Set `auth_provider` to GOOGLE
5. Store `provider_id` for future lookups

### 5. GoogleCalendarService
**Location**: `com.example.todoapp.service.GoogleCalendarService`

**Responsibilities**:
- Create/update/delete Google Calendar events
- Token refresh when access token expires
- Fallback to stored tokens if OAuth2AuthorizedClient unavailable

**Key Methods**:
```java
void createEventForTask(User user, Task task)
void updateEventForTask(User user, Task task)
void deleteEventForTask(User user, Task task)
```

**API Calls**:
- POST `/calendar/v3/calendars/primary/events`
- PUT `/calendar/v3/calendars/primary/events/{eventId}`
- DELETE `/calendar/v3/calendars/primary/events/{eventId}`

**Token Management**:
- Uses `OAuth2AuthorizedClient` if available
- Falls back to `User.providerAccessToken`
- Refreshes tokens automatically on 401 Unauthorized

---

## Controllers & Endpoints

### AuthApiController
**Base Path**: `/api/auth`

| Method | Endpoint | Description | Auth Required |
|--------|----------|-------------|---------------|
| POST | `/register` | Register new user | No |
| POST | `/login` | Login with email/password | No |
| GET | `/me` | Get current user profile | Yes |
| PUT | `/profile` | Update user profile | Yes |
| POST | `/logout` | Logout current session | Yes |

### TaskAPIController
**Base Path**: `/api/tasks`

| Method | Endpoint | Description | Auth Required |
|--------|----------|-------------|---------------|
| GET | `/` | Get all tasks for current user | Yes |
| POST | `/` | Create new task | Yes |
| PUT | `/{id}` | Update task by ID | Yes |
| DELETE | `/{id}` | Delete task by ID | Yes |
| PATCH | `/{id}/toggle` | Toggle task completion | Yes |

**Request Body** (POST/PUT):
```json
{
  "title": "Buy groceries",
  "description": "Milk, eggs, bread",
  "priority": "HIGH",
  "startTime": "2026-01-17T09:00:00",
  "endTime": "2026-01-17T10:00:00",
  "timeZone": "Europe/Sofia"
}
```

### OAuth2Controller
**Base Path**: `/api/oauth2`

| Method | Endpoint | Description | Auth Required |
|--------|----------|-------------|---------------|
| GET | `/user` | Get OAuth2 user attributes | Yes |
| GET | `/status` | Check OAuth2 authentication status | Yes |

### TestMailController
**Base Path**: `/test-mail`

| Method | Endpoint | Description | Auth Required |
|--------|----------|-------------|---------------|
| GET | `/` | Send test email to verify SMTP | No |

**Response**:
```json
{
  "message": "Test email sent to todortodoapp@gmail.com"
}
```

---

## Scheduled Tasks

### Daily Reminder Job

**Service**: `ReminderService`  
**Schedule**: Every day at **19:00** (7 PM)  
**Cron Expression**: `0 0 19 * * *`

**Purpose**: Send email reminders to users for tasks due the next day.

**Logic**:
1. Query `tasks` where `start_time` is between tomorrow 00:00 and 23:59:59
2. Group tasks by user
3. For each user, build a single email listing all their tasks
4. Send via JavaMailSender

**SQL Query** (equivalent):
```sql
SELECT * FROM tasks 
WHERE start_time >= CURRENT_DATE + INTERVAL '1 day'
  AND start_time < CURRENT_DATE + INTERVAL '2 days'
```

**Email Provider**: Gmail SMTP (`todortodoapp@gmail.com`)

---

## External Integrations

### 1. Google OAuth2 Login

**Provider**: `accounts.google.com`  
**Client ID**: (stored in `application.properties`, keep secret)  
**Redirect URI**: `http://localhost:8080/login/oauth2/code/google`  
**Scopes**: `openid`, `profile`, `email`, `https://www.googleapis.com/auth/calendar`

**Configuration** (`application.properties`):
```properties
spring.security.oauth2.client.registration.google.client-id=${GOOGLE_CLIENT_ID}
spring.security.oauth2.client.registration.google.client-secret=${GOOGLE_CLIENT_SECRET}
spring.security.oauth2.client.registration.google.scope=openid,profile,email,https://www.googleapis.com/auth/calendar
spring.security.oauth2.client.registration.google.redirect-uri=http://localhost:8080/login/oauth2/code/google
```

**Flow**:
1. User clicks "Login with Google" on frontend
2. Frontend redirects to `/oauth2/authorization/google`
3. User grants permissions on Google consent screen
4. Google redirects back with authorization code
5. Backend exchanges code for access token
6. `CustomOidcUserService` processes user and creates/updates account
7. Session established; frontend receives user info

### 2. Google Calendar API

**Base URL**: `https://www.googleapis.com/calendar/v3`  
**Authentication**: OAuth2 Bearer token

**Features**:
- Create calendar event when task is created (if `startTime` present)
- Update calendar event when task is modified
- Delete calendar event when task is deleted

**Event Structure**:
```json
{
  "summary": "Buy groceries",
  "start": {
    "dateTime": "2026-01-17T09:00:00",
    "timeZone": "Europe/Sofia"
  },
  "end": {
    "dateTime": "2026-01-17T10:00:00",
    "timeZone": "Europe/Sofia"
  },
  "reminders": {
    "useDefault": false,
    "overrides": [
      { "method": "popup", "minutes": 30 }
    ]
  }
}
```

**Token Storage**:
- `provider_access_token` (2000 chars)
- `provider_refresh_token` (2000 chars)
- `provider_token_expiry` (timestamp)

**Token Refresh**: Automatic on 401 Unauthorized response.

### 3. Email Service (SMTP)

**Provider**: Gmail  
**Host**: `smtp.gmail.com`  
**Port**: 587 (STARTTLS)  
**Username**: `todortodoapp@gmail.com`  
**Password**: App-specific password

**Configuration** (`application.properties`):
```properties
spring.mail.host=smtp.gmail.com
spring.mail.port=587
spring.mail.username=todortodoapp@gmail.com
spring.mail.password=REMOVED
spring.mail.properties.mail.smtp.auth=true
spring.mail.properties.mail.smtp.starttls.enable=true
```

**Use Cases**:
- Daily task reminders
- Welcome emails (on registration)
- Test emails (`/test-mail` endpoint)

---

## Testing

### Test Structure
```
src/test/java/com/example/todoapp/service/
├── TaskServiceTest.java             # Task CRUD operations
├── UserServiceTest.java             # User management
├── MyUserdetailsServiceTest.java    # Spring Security integration
├── ReminderServiceTest.java         # Email reminder logic
├── OAuth2UserServiceTest.java       # OAuth2 user processing
└── GoogleCalendarServiceTest.java   # Calendar API integration (NEW)
```

### Running Tests

**Run all tests**:
```bash
mvn test
```

**Run specific test class**:
```bash
mvn test -Dtest=ReminderServiceTest
```

**With coverage**:
```bash
mvn test jacoco:report
```

### Test Coverage

| Service | Test Class | Coverage |
|---------|------------|----------|
| TaskService | TaskServiceTest | ✅ Core CRUD |
| UserService | UserServiceTest | ✅ Registration, lookup |
| MyUserDetailsService | MyUserdetailsServiceTest | ✅ Spring Security loading |
| ReminderService | ReminderServiceTest | ✅ Email grouping, scheduling |
| OAuth2UserService | OAuth2UserServiceTest | ✅ User processing |
| GoogleCalendarService | GoogleCalendarServiceTest | ✅ Create/update/delete events |

**Testing Tools**:
- **JUnit 5**: Test framework
- **Mockito**: Mocking dependencies
- **AssertJ**: Fluent assertions

---

## Configuration

### application.properties

**Database**:
```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/todo_db
spring.datasource.username=tad
spring.datasource.password=REMOVED
spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true
```

**Security**:
```properties
server.servlet.session.cookie.same-site=Lax
server.servlet.session.cookie.secure=false
server.servlet.session.cookie.http-only=true
```

**OAuth2** (Google):
```properties
# Set these via environment variables: GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET
spring.security.oauth2.client.registration.google.client-id=${GOOGLE_CLIENT_ID:}
spring.security.oauth2.client.registration.google.client-secret=${GOOGLE_CLIENT_SECRET:}
spring.security.oauth2.client.registration.google.scope=openid,profile,email,https://www.googleapis.com/auth/calendar
spring.security.oauth2.client.registration.google.redirect-uri=http://localhost:8080/login/oauth2/code/google
```

**Email (SMTP)**:
```properties
spring.mail.host=smtp.gmail.com
spring.mail.port=587
spring.mail.username=todortodoapp@gmail.com
spring.mail.password=REMOVED
spring.mail.properties.mail.smtp.auth=true
spring.mail.properties.mail.smtp.starttls.enable=true
```

**Thymeleaf** (disabled for React SPA):
```properties
spring.thymeleaf.enabled=false
spring.thymeleaf.check-template-location=false
```

---

## Running the Application

### Prerequisites
1. **Java 17** installed
2. **Maven 3.x** installed
3. **PostgreSQL** running on `localhost:5432`
4. Database `todo_db` created with user `tad:tad`

### Database Setup

**Create database**:
```sql
CREATE DATABASE todo_db;
CREATE USER tad WITH PASSWORD 'tad';
GRANT ALL PRIVILEGES ON DATABASE todo_db TO tad;
```

**Schema creation**: Automatic via `spring.jpa.hibernate.ddl-auto=update`

### Start Backend

**Option 1: Maven**:
```bash
cd todoapp
mvn spring-boot:run
```

**Option 2: JAR**:
```bash
mvn clean package
java -jar target/todoapp-0.0.1-SNAPSHOT.jar
```

**Backend runs on**: `http://localhost:8080`

### Verify Startup

**Check health**:
```bash
curl http://localhost:8080/
```

**Expected response**: Welcome page or 200 OK.

**Test email**:
```bash
curl http://localhost:8080/test-mail
```

**View Swagger UI** (if enabled):
```
http://localhost:8080/swagger-ui/index.html
```

### Environment Variables (Optional)

Override properties via environment variables:
```bash
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/todo_db
export SPRING_DATASOURCE_USERNAME=tad
export SPRING_DATASOURCE_PASSWORD=REMOVED
export SPRING_MAIL_USERNAME=your-email@gmail.com
export SPRING_MAIL_PASSWORD=your-app-password
```

---

## API Documentation

Full API documentation with request/response examples is available in:
- **[API_DOCUMENTATION.md](API_DOCUMENTATION.md)** - Detailed endpoint docs with frontend integration examples

---

## Troubleshooting

### Common Issues

**1. Database Connection Failed**
```
Error: Connection to localhost:5432 refused
```
**Solution**: Start PostgreSQL and verify credentials.

**2. OAuth2 Login Fails**
```
Error: redirect_uri_mismatch
```
**Solution**: Ensure redirect URI in Google Console matches `http://localhost:8080/login/oauth2/code/google`.

**3. Email Not Sending**
```
Error: Authentication failed
```
**Solution**: Use Gmail app-specific password, not account password. Enable "Less secure app access" or use OAuth2 for Gmail.

**4. Task Reminder Not Triggered**
**Solution**: Verify server time matches cron schedule (19:00). Check `ReminderService` logs.

**5. Calendar Sync Fails**
```
Error: 401 Unauthorized
```
**Solution**: Refresh OAuth2 token or re-authenticate with Google.

---

## Development Tips

### Debugging OAuth2
Enable debug logging in `application.properties`:
```properties
logging.level.org.springframework.security.oauth2=DEBUG
logging.level.com.example.todoapp.config=DEBUG
```

### Testing Reminders Locally
Temporarily change cron to run every minute:
```java
@Scheduled(cron = "0 * * * * *")  // Every minute
```
**Remember to revert** to `0 0 19 * * *` after testing.

### H2 Console (Development Only)
For quick testing without PostgreSQL, add:
```xml
<dependency>
    <groupId>com.h2database</groupId>
    <artifactId>h2</artifactId>
    <scope>runtime</scope>
</dependency>
```
```properties
spring.datasource.url=jdbc:h2:mem:testdb
spring.h2.console.enabled=true
```

---

## Security Best Practices

1. **Never commit credentials**: Use environment variables or secrets management
2. **Use HTTPS in production**: Set `server.servlet.session.cookie.secure=true`
3. **Rotate secrets regularly**: OAuth2 client secrets, database passwords
4. **Enable CSRF for web forms**: Currently disabled for REST API
5. **Rate limiting**: Consider adding for login endpoint
6. **Input validation**: All DTOs use `@Valid` annotations

---

## Future Enhancements

- [ ] Add pagination for task lists
- [ ] Implement task sharing between users
- [ ] Add task tags/categories
- [ ] Support recurring tasks
- [ ] WebSocket notifications for real-time updates
- [ ] Redis session store for horizontal scaling
- [ ] GraphQL API alongside REST
- [ ] Multi-tenant support

---

## Contributors & Maintenance

**Project Owner**: Todor  
**Email**: todortodoapp@gmail.com  
**Repository**: (Add GitHub URL here)

**Documentation Last Updated**: January 16, 2026

---

## License

(Add license information here)

# Class Architecture & Relationship Guide

## System Overview

```
┌─────────────────────────────────────────────────────────────────┐
│                        FRONTEND (React)                          │
├─────────────────────────────────────────────────────────────────┤
│                                                                   │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐            │
│  │   App.jsx    │  │  TaskList    │  │  Profile     │            │
│  │              │  │    .jsx      │  │    .jsx      │            │
│  ├──────────────┤  ├──────────────┤  ├──────────────┤            │
│  │ Auth Check   │  │ Task CRUD    │  │ User Profile │            │
│  │ Theme Mgmt   │  │ Time Input   │  │ Password Chg │            │
│  └──────────────┘  └──────────────┘  └──────────────┘            │
│         │                   │                  │                  │
│         └───────────┬───────┴──────────┬───────┘                  │
│                     │                  │                          │
│              ┌──────▼──────┐   ┌──────▼──────┐                   │
│              │   Login.jsx  │   │   Vite      │                   │
│              │              │   │  Proxy      │                   │
│              │ OAuth2 Link  │   │  Routes     │                   │
│              └──────────────┘   └──────┬──────┘                   │
│                                        │ /api/*                   │
└────────────────────────────────────────┼───────────────────────────┘
                                         │ (HTTP)
                                         ▼
┌─────────────────────────────────────────────────────────────────┐
│                  SPRING BOOT (Port 8080)                         │
├─────────────────────────────────────────────────────────────────┤
│                                                                   │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │           CONTROLLERS (Handle Requests)                    │ │
│  ├────────────────────────────────────────────────────────────┤ │
│  │                                                              │ │
│  │  ┌──────────────────────┐    ┌─────────────────────────┐   │ │
│  │  │ AuthApiController    │    │  TaskAPIController      │   │ │
│  │  │                      │    │                         │   │ │
│  │  │ Methods:             │    │ Methods:                │   │ │
│  │  │ - register()         │    │ - getAll()              │   │ │
│  │  │ - login()            │    │ - create() ──┐          │   │ │
│  │  │ - getCurrentUser()   │    │ - update()   │          │   │ │
│  │  │ - updateProfile()    │    │ - delete() ──┼──┐       │   │ │
│  │  │ - changePassword()   │    │              │  │       │   │ │
│  │  └──────┬───────────────┘    └──────────────┼──┼───────┘   │ │
│  │         │                                    │  │            │ │
│  │         └────────────┬──────────────────┬────┘  │            │ │
│  │                      │                  │       │            │ │
│  └──────────────────────┼──────────────────┼───────┼────────────┘ │
│                         │                  │       │               │
│  ┌──────────────────────┼──────────────────┼───────┼────────────┐ │
│  │         SERVICES (Business Logic)      │       │            │ │
│  ├──────────────────────────────────────────┬───────┼────────────┤ │
│  │                                          │       │            │ │
│  │  ┌──────────────────────┐   ┌────────────▼──┐   │            │ │
│  │  │   UserService        │   │GoogleCalendar │   │            │ │
│  │  │                      │   │   Service     │   │            │ │
│  │  │ Methods:             │   │               │   │            │ │
│  │  │ - register()         │   │ Methods:      │   │            │ │
│  │  │ - verifyPassword()   │   │ - create      │   │            │ │
│  │  │ - updatePassword()   │   │   EventFor    │◄──┘            │ │
│  │  │ - save()             │   │   Task()      │                │ │
│  │  └──────┬───────────────┘   │ - deleteEvent │                │ │
│  │         │                   │   ForTask()   │                │ │
│  │         │                   │ - getValid    │                │ │
│  │         │                   │   AccessToken │                │ │
│  │         │                   └────────┬──────┘                │ │
│  │         │                            │                      │ │
│  └─────────┼────────────────────────────┼──────────────────────┘ │
│            │                            │                        │
│  ┌─────────▼────────────────────────────▼──────────────────────┐ │
│  │       REPOSITORIES (Database Access)                        │ │
│  ├──────────────────────────────────────────────────────────────┤ │
│  │                                                              │ │
│  │  ┌──────────────────┐          ┌────────────────────────┐  │ │
│  │  │  UserRepository  │          │  TaskRepository        │  │ │
│  │  │                  │          │                        │  │ │
│  │  │ Methods:         │          │ Methods:               │  │ │
│  │  │ - findById()     │          │ - findById()           │  │ │
│  │  │ - findByEmail()  │          │ - findAllByUser()      │  │ │
│  │  │ - findByUsername │          │ - save()               │  │ │
│  │  │ - save()         │          │ - deleteById()         │  │ │
│  │  │ - deleteById()   │          └────────────────────────┘  │ │
│  │  └──────────────────┘                                        │ │
│  │                                                              │ │
│  └──────────────────────────────────────────────────────────────┘ │
│            │                            │                        │
│  ┌─────────▼────────────────────────────▼──────────────────────┐ │
│  │    MODELS/ENTITIES (Database Mapping)                       │ │
│  ├──────────────────────────────────────────────────────────────┤ │
│  │                                                              │ │
│  │  ┌──────────────────┐          ┌────────────────────────┐  │ │
│  │  │     User         │◄─────┐   │     Task               │  │ │
│  │  │   (JPA Entity)   │      │   │   (JPA Entity)         │  │ │
│  │  │                  │      │   │                        │  │ │
│  │  │ Fields:          │      │   │ Fields:                │  │ │
│  │  │ - id             │      │   │ - id                   │  │ │
│  │  │ - username       │      └───│ - title                │  │ │
│  │  │ - email          │          │ - startTime            │  │ │
│  │  │ - password       │          │ - endTime              │  │ │
│  │  │ - provider       │          │ - timeZone             │  │ │
│  │  │   AccessToken    │          │ - calendarEventId      │  │ │
│  │  │ - provider       │          │ - completed            │  │ │
│  │  │   RefreshToken   │          │ - priority             │  │ │
│  │  │ - provider       │          │ - user (FK)            │  │ │
│  │  │   TokenExpiry    │          └────────────────────────┘  │ │
│  │  │ - theme          │                                        │ │
│  │  │ - profilePicture │          @OneToMany                   │ │
│  │  │                  │◄─────────────────┐                    │ │
│  │  └──────────────────┘                  │                    │ │
│  │                                    @ManyToOne                │ │
│  │                                                              │ │
│  └──────────────────────────────────────────────────────────────┘ │
│                         │                                          │
└─────────────────────────┼──────────────────────────────────────────┘
                          │
                          ▼
┌─────────────────────────────────────────────────────────────────┐
│             POSTGRESQL DATABASE                                  │
├─────────────────────────────────────────────────────────────────┤
│                                                                   │
│  ┌──────────────────┐              ┌────────────────────────┐   │
│  │   users table    │              │   tasks table          │   │
│  │                  │              │                        │   │
│  │ - id (PK)        │◄─────┐       │ - id (PK)              │   │
│  │ - username       │      │       │ - title                │   │
│  │ - email          │      │       │ - start_time           │   │
│  │ - password       │      │       │ - end_time             │   │
│  │ - provider_...   │      │       │ - time_zone            │   │
│  │   access_token   │      │       │ - calendar_event_id    │   │
│  │ - provider_...   │      │       │ - completed            │   │
│  │   refresh_token  │      │       │ - priority             │   │
│  │ - provider_...   │      └───────│ - user_id (FK)         │   │
│  │   token_expiry   │              └────────────────────────┘   │
│  │ - theme          │                                            │
│  │ - profilePicture │                                            │
│  └──────────────────┘                                            │
│                                                                   │
└─────────────────────────────────────────────────────────────────┘
                          │
                          │ SQL (Hibernate ORM)
                          ▼
┌─────────────────────────────────────────────────────────────────┐
│        GOOGLE SERVICES (External APIs)                          │
├─────────────────────────────────────────────────────────────────┤
│                                                                   │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │  Google OAuth2 API                                        │  │
│  │  - https://accounts.google.com/o/oauth2/v2/auth          │  │
│  │  - https://www.googleapis.com/oauth2/v4/token            │  │
│  │  - https://www.googleapis.com/oauth2/v2/userinfo         │  │
│  │                                                            │  │
│  │  Use Case: User authentication                            │  │
│  └──────────────────────────────────────────────────────────┘  │
│                                                                   │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │  Google Calendar API v3                                   │  │
│  │  - https://www.googleapis.com/calendar/v3/calendars/     │  │
│  │    primary/events                                         │  │
│  │                                                            │  │
│  │  Use Cases:                                               │  │
│  │  - POST: Create task event                               │  │
│  │  - DELETE: Remove task event                             │  │
│  │                                                            │  │
│  │  Auth: Bearer token from providerAccessToken             │  │
│  └──────────────────────────────────────────────────────────┘  │
│                                                                   │
└─────────────────────────────────────────────────────────────────┘
```

## Class Dependency Flow

### Authentication Flow (Registration/Login)

```
Login.jsx / Register.jsx (Frontend)
    ↓
    └──> fetch('/api/auth/register' or '/api/auth/login')
         ↓
         AuthApiController
         ├─ register(): RegisterRequest → UserService.register()
         ├─ login(): LoginRequest → AuthenticationManager
         └─ getCurrentUser(): SecurityContextHolder → User
              ↓
              UserService
              ├─ register(): PasswordEncoder.encode() → UserRepository.save()
              ├─ verifyPassword(): PasswordEncoder.matches()
              └─ updatePassword(): PasswordEncoder.encode() → UserRepository.save()
                   ↓
                   UserRepository
                   └─ save(User) → PostgreSQL users table
```

### Task Management Flow

```
TaskList.jsx (Frontend)
    ├─ fetchTasks(): GET /api/tasks?userId=X
    ├─ handleAddTask(): POST /api/tasks?userId=X
    ├─ handleEditTask(): PUT /api/tasks/{id}?userId=X
    └─ handleDeleteTask(): DELETE /api/tasks/{id}?userId=X
         ↓
         TaskAPIController
         ├─ getAll(): UserRepository → TaskRepository.findAllByUser()
         ├─ create(): TaskRepository.save() → GoogleCalendarService.createEventForTask()
         ├─ update(): TaskRepository.save()
         └─ delete(): GoogleCalendarService.deleteEventForTask() → TaskRepository.deleteById()
              ├─ TaskRepository → PostgreSQL tasks table
              └─ GoogleCalendarService
                   ├─ getValidAccessToken(User) → providerAccessToken or refresh
                   ├─ createEventForTask(): RestTemplate → Google Calendar API
                   └─ deleteEventForTask(): RestTemplate → Google Calendar API
                        ↓
                        User.providerAccessToken (from CustomOAuth2UserService)
```

### OAuth2 Authentication Flow

```
Login.jsx
    └─ <a href="/oauth2/authorization/google">
         ↓
         Vite Proxy (/oauth2 → http://localhost:8080)
         ↓
         SecurityConfig (Spring OAuth2)
         └─ OAuth2 redirect to Google
              ↓
              [User logs in to Google]
              ↓
              Google redirects to /login/oauth2/code/google?code=...
              ↓
              Spring OAuth2 exchanges code for token
              ↓
              CustomOAuth2UserService.loadUser()
              ├─ super.loadUser() → Get user info from Google
              ├─ UserRepository.findByEmail() → Existing user?
              ├─ Create or update User
              └─ Store tokens: providerAccessToken, providerRefreshToken, providerTokenExpiry
                   ↓
                   UserRepository.save() → PostgreSQL users table
                   ↓
                   Spring Security sets authentication context
                   ↓
                   Frontend gains access to authenticated resources
```

### Google Calendar Event Creation Flow

```
TaskList.jsx: handleAddTask()
    ├─ Validate: endTime > startTime
    ├─ Detect timezone: Intl.DateTimeFormat().resolvedOptions().timeZone
    └─ POST /api/tasks?userId=X
         ↓
         TaskAPIController.create()
         ├─ Get user from UserRepository
         ├─ Set task.user = user
         └─ TaskRepository.save() → Task created with ID
              ↓
              GoogleCalendarService.createEventForTask(user, task)
              ├─ getValidAccessToken(user)
              │   ├─ Try OAuth2AuthorizedClient (from Spring context)
              │   ├─ Fall back to user.getProviderAccessToken()
              │   └─ If expired: Call refreshAccessToken()
              │        └─ Use providerRefreshToken → Get new token → Save to user
              ├─ Construct event JSON
              │   ├─ summary = task.getTitle()
              │   ├─ start.dateTime = task.getStartTime()
              │   ├─ start.timeZone = task.getTimeZone()
              │   ├─ end.dateTime = task.getEndTime()
              │   └─ end.timeZone = task.getTimeZone()
              ├─ RestTemplate.postForEntity()
              │   └─ POST https://www.googleapis.com/calendar/v3/calendars/primary/events
              │       ├─ Header: Authorization: Bearer {token}
              │       └─ Body: JSON event object
              ├─ Parse response → Get event ID
              ├─ task.setCalendarEventId(eventId)
              └─ TaskRepository.save() → Task updated with calendarEventId
                   ↓
                   Return 201 Created with Task object
                        ↓
                        Frontend receives task with calendarEventId
```

## Configuration Classes

### SecurityConfig
- Configures Spring Security
- Enables OAuth2 login
- Sets up CORS for frontend
- Integrates CustomOAuth2UserService

### CustomOAuth2UserService (extends DefaultOAuth2UserService)
- Handles OAuth2 user loading
- Creates/updates User from Google info
- Stores OAuth2 tokens
- Saves user to database

## Data Flow Summary

1. **Frontend sends request** → Vite proxies to backend
2. **Controller receives request** → Routes to service methods
3. **Service processes business logic** → Calls repositories
4. **Repository maps to entities** → Queries PostgreSQL via Hibernate
5. **Response serialized to JSON** → Sent to frontend
6. **Frontend updates UI** → Re-renders components

## Token Management Architecture

```
User Entity (Database)
├─ providerAccessToken (VARCHAR 2000)
│   └─ Used for Google Calendar API calls
│   └─ Refreshed on 401 error
├─ providerRefreshToken (VARCHAR 2000)
│   └─ Used to get new accessToken
│   └─ Stored securely in database
└─ providerTokenExpiry (TIMESTAMP)
    └─ Checked before making API calls
    └─ Triggers refresh if expired

OAuth2AuthorizedClient (Spring Session)
├─ Fresh token from authorization server
├─ Preferred over stored token
└─ Fallback to User entity if not available

GoogleCalendarService
└─ Priority: OAuth2AuthorizedClient > stored > refresh token > null
```

## File Organization

```
src/main/java/com/example/todoapp/
├─ TodoappApplication.java (Main entry point)
├─ controller/
│   ├─ AuthApiController.java
│   └─ TaskAPIController.java
├─ service/
│   ├─ UserService.java
│   └─ GoogleCalendarService.java
├─ repository/
│   ├─ UserRepository.java
│   └─ TaskRepository.java
├─ model/
│   ├─ User.java
│   └─ Task.java
├─ config/
│   ├─ SecurityConfig.java
│   └─ CustomOAuth2UserService.java
├─ dto/
│   ├─ RegisterRequest.java
│   └─ LoginRequest.java
└─ mapper/
    └─ [MapStruct mappers]

frontend/src/
├─ App.jsx
├─ pages/
│   ├─ Login.jsx
│   ├─ Register.jsx
│   ├─ Profile.jsx
│   └─ TaskList.jsx
├─ components/
│   └─ Navigation.jsx
├─ styles/
│   └─ [CSS files]
└─ vite.config.js
```

---

## Quick Reference: Which Class Does What?

| Responsibility | Class | Location |
|---|---|---|
| Handle login/register requests | AuthApiController | controller/ |
| Handle task requests | TaskAPIController | controller/ |
| Implement registration logic | UserService | service/ |
| Implement password verification | UserService | service/ |
| Sync with Google Calendar | GoogleCalendarService | service/ |
| Store/retrieve users | UserRepository | repository/ |
| Store/retrieve tasks | TaskRepository | repository/ |
| User data model | User | model/ |
| Task data model | Task | model/ |
| OAuth2 user processing | CustomOAuth2UserService | config/ |
| Spring Security setup | SecurityConfig | config/ |
| Task form and list | TaskList.jsx | pages/ |
| User profile page | Profile.jsx | pages/ |
| Login page | Login.jsx | pages/ |
| Navigation bar | Navigation.jsx | components/ |
| Proxy routes | vite.config.js | root/ |

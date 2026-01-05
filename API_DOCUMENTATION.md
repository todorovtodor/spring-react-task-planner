# TodoApp API Documentation

## Table of Contents
1. [API Overview](#api-overview)
2. [Authentication APIs](#authentication-apis)
3. [Task Management APIs](#task-management-apis)
4. [Google OAuth2 Integration](#google-oauth2-integration)
5. [Google Calendar Integration](#google-calendar-integration)
6. [Frontend-Backend Communication Flow](#frontend-backend-communication-flow)

---

## API Overview

### Base URL
- **Development**: `http://localhost:8080`
- **Frontend Proxy**: `http://localhost:5173/api` (proxies to backend)

### Request/Response Format
- All requests/responses use JSON format
- Authentication via Spring Security Session cookies
- CORS enabled for `http://localhost:5173`

---

## Authentication APIs

### 1. User Registration
**Endpoint**: `POST /api/auth/register`

**Request Body**:
```json
{
  "username": "john_doe",
  "email": "john@example.com",
  "password": "secure_password123"
}
```

**Response** (201 Created):
```json
{
  "id": 1,
  "username": "john_doe",
  "email": "john@example.com",
  "message": "Registration successful"
}
```

**Frontend Implementation**:
- **File**: `frontend/src/pages/Register.jsx`
- **Function**: `handleRegister()`
- **Code**:
```javascript
const res = await fetch(`/api/auth/register`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password, email })
})
```

**Backend Implementation**:
- **Class**: `com.example.todoapp.controller.AuthApiController`
- **Method**: `register(RegisterRequest request)`
- **Process**:
  1. `UserService.register()` - Creates user with BCrypt-hashed password
  2. `UserRepository.save()` - Saves to database
  3. Sends welcome email (if JavaMailSender available)

**Frontend Flow**:
1. User enters credentials in Register form
2. Frontend sends POST request to `/api/auth/register`
3. Backend validates and creates user in database
4. Hashes password using BCrypt
5. Returns user info on success
6. Frontend navigates to login

---

### 2. User Login
**Endpoint**: `POST /api/auth/login`

**Request Body**:
```json
{
  "email": "john@example.com",
  "password": "secure_password123"
}
```

**Response** (200 OK):
```json
{
  "id": 1,
  "username": "john_doe",
  "email": "john@example.com",
  "message": "Login successful"
}
```

**Frontend Implementation**:
- **File**: `frontend/src/pages/Login.jsx`
- **Function**: `handleLogin()`
- **Code**:
```javascript
const res = await fetch(`/api/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password })
})
const user = await res.json()
localStorage.setItem('user', JSON.stringify(user))
```

**Backend Implementation**:
- **Class**: `com.example.todoapp.controller.AuthApiController`
- **Method**: `login(LoginRequest request)`
- **Services Used**:
  - `UserService.findByEmail()` - Locates user
  - `AuthenticationManager.authenticate()` - Validates password
  - `SecurityContextHolder.getContext().setAuthentication()` - Sets session
- **Classes Referenced**:
  - `com.example.todoapp.model.User`
  - `org.springframework.security.authentication.UsernamePasswordAuthenticationToken`

**Backend Process**:
1. Find user by email in `UserRepository`
2. Authenticate using `AuthenticationManager`
3. Compare provided password with stored BCrypt hash
4. Set `SecurityContextHolder` with authentication
5. Return user info to frontend

**Frontend Process**:
1. User submits login form
2. Frontend stores user object in localStorage
3. Redirects to task list
4. Session cookie automatically sent with subsequent requests

---

### 3. Get Current User Profile
**Endpoint**: `GET /api/auth/me`

**Headers**:
```
Content-Type: application/json
Cookie: JSESSIONID=xxx (automatically sent)
```

**Response** (200 OK):
```json
{
  "id": 1,
  "username": "john_doe",
  "email": "john@example.com",
  "createdDate": "2026-01-04",
  "authProvider": "ROLE_USER"
}
```

**Error Response** (401 Unauthorized):
```json
{
  "message": "Not authenticated"
}
```

**Frontend Implementation**:
- **File**: `frontend/src/pages/Profile.jsx`
- **Function**: `fetchUserProfile()`
- **Note**: Currently loads user from localStorage instead of API call
- **Code**:
```javascript
const storedUser = localStorage.getItem('user')
const userData = JSON.parse(storedUser)
setUser(userData)
```

**Backend Implementation**:
- **Class**: `com.example.todoapp.controller.AuthApiController`
- **Method**: `getCurrentUser()`
- **Services Used**:
  - `SecurityContextHolder.getContext().getAuthentication()` - Gets current user
  - `UserService.findByUsername()` - Loads user details

---

### 4. Update User Profile
**Endpoint**: `PUT /api/auth/profile`

**Request Body**:
```json
{
  "username": "new_username",
  "email": "newemail@example.com"
}
```

**Response** (200 OK):
```json
{
  "id": 1,
  "username": "new_username",
  "email": "newemail@example.com",
  "message": "Profile updated successfully"
}
```

**Frontend Implementation**:
- **File**: `frontend/src/pages/Profile.jsx`
- **Function**: `handleUpdateProfile()`
- **Code**:
```javascript
const res = await fetch(`/api/auth/profile`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(form)
})
if (!res.ok) throw new Error('Failed to update profile')
setUser(form)
setEditing(false)
```

**Backend Implementation**:
- **Class**: `com.example.todoapp.controller.AuthApiController`
- **Method**: `updateProfile(Map<String, String> request)`
- **Services Used**:
  - `SecurityContextHolder.getContext().getAuthentication()` - Gets current user
  - `UserService.findByUsername()` - Loads user
  - `UserService.save()` - Persists changes
- **Classes Referenced**:
  - `com.example.todoapp.model.User`
  - `com.example.todoapp.repository.UserRepository`

**Backend Process**:
1. Get current user from SecurityContext
2. Update username/email fields
3. Save user to database via `UserRepository.save()`
4. Return updated user info

---

### 5. Change Password
**Endpoint**: `POST /api/auth/change-password`

**Request Body**:
```json
{
  "oldPassword": "current_password",
  "newPassword": "new_secure_password"
}
```

**Response** (200 OK):
```json
{
  "message": "Password changed successfully"
}
```

**Error Response** (400 Bad Request):
```json
{
  "message": "Current password is incorrect"
}
```

**Frontend Implementation**:
- **File**: `frontend/src/pages/Profile.jsx`
- **Function**: `handleChangePassword()`
- **Code**:
```javascript
const res = await fetch(`/api/auth/change-password`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
        oldPassword: passwordForm.oldPassword,
        newPassword: passwordForm.newPassword
    })
})
if (!res.ok) {
    const errData = await res.json()
    throw new Error(errData.message)
}
```

**Backend Implementation**:
- **Class**: `com.example.todoapp.controller.AuthApiController`
- **Method**: `changePassword(Map<String, String> request)`
- **Services Used**:
  - `SecurityContextHolder.getContext().getAuthentication()` - Gets current user
  - `UserService.findByUsername()` - Loads user
  - `UserService.verifyPassword()` - Validates old password
  - `UserService.updatePassword()` - Encodes and saves new password
- **Security Classes Referenced**:
  - `org.springframework.security.crypto.password.PasswordEncoder` - BCrypt encoding

**Backend Process**:
1. Get current user from SecurityContext via `SecurityContextHolder`
2. Call `UserService.verifyPassword()` to check old password using `PasswordEncoder.matches()`
3. If correct, encode new password with BCrypt via `PasswordEncoder.encode()`
4. Update `user.password` field
5. Call `UserRepository.save()` to persist changes

---

## Task Management APIs

### 1. Get All Tasks
**Endpoint**: `GET /api/tasks?userId={userId}`

**Query Parameters**:
- `userId` (required): User's ID

**Response** (200 OK):
```json
[
  {
    "id": 1,
    "title": "Do dishes",
    "completed": false,
    "startTime": "2026-01-04T20:00:00",
    "endTime": "2026-01-04T20:30:00",
    "timeZone": "Europe/Sofia",
    "priority": "MEDIUM",
    "calendarEventId": "google_event_123",
    "user": { "id": 1 }
  }
]
```

**Frontend Implementation**:
- **File**: `frontend/src/pages/TaskList.jsx`
- **Function**: `fetchTasks()`
- **Code**:
```javascript
const res = await fetch(`/api/tasks?userId=${user.id}`)
if (!res.ok) {
    if (res.status === 401) navigate('/login')
    throw new Error('Failed to fetch tasks')
}
const data = await res.json()
setTasks(data)
```
- **Hook**: Called in `useEffect` when component mounts

**Backend Implementation**:
- **Class**: `com.example.todoapp.controller.TaskAPIController`
- **Method**: `getAll(Long userId)`
- **Services Used**:
  - `UserRepository.findById()` - Gets user
  - `TaskRepository.findAllByUser()` - Queries all tasks
- **Query**: Tasks sorted by `startTime` ascending
- **Classes Referenced**:
  - `com.example.todoapp.model.Task`
  - `com.example.todoapp.model.User`

---

### 2. Create Task
**Endpoint**: `POST /api/tasks?userId={userId}`

**Request Body**:
```json
{
  "title": "Do dishes",
  "startTime": "2026-01-04T20:00:00",
  "endTime": "2026-01-04T20:30:00",
  "timeZone": "Europe/Sofia",
  "priority": "MEDIUM",
  "completed": false
}
```

**Response** (201 Created):
```json
{
  "id": 1,
  "title": "Do dishes",
  "completed": false,
  "startTime": "2026-01-04T20:00:00",
  "endTime": "2026-01-04T20:30:00",
  "timeZone": "Europe/Sofia",
  "priority": "MEDIUM",
  "calendarEventId": "google_event_123"
}
```

**Frontend Implementation**:
- **File**: `frontend/src/pages/TaskList.jsx`
- **Function**: `handleAddTask(e)`
- **State Variables**:
  - `newTask` - Holds form data (title, startDate, startTime, endDate, endTime)
- **Validation**:
  - Checks all fields are filled
  - Ensures `endTime > startTime` with error message
  - Auto-detects timezone: `Intl.DateTimeFormat().resolvedOptions().timeZone`
- **Code**:
```javascript
const startDateTime = new Date(`${newTask.startDate}T${newTask.startTime}`)
const endDateTime = new Date(`${newTask.endDate}T${newTask.endTime}`)
if (endDateTime <= startDateTime) {
    setError('End time must be after start time')
    return
}

const startTime = `${newTask.startDate}T${newTask.startTime}`
const endTime = `${newTask.endDate}T${newTask.endTime}`
const timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone

const res = await fetch(`/api/tasks?userId=${user.id}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ title: newTask.title, startTime, endTime, timeZone })
})
```
- **UI Components**:
  - Date inputs: `<input type="date">`
  - Hour dropdown: `[0, 15, 30, 45].map()` (15-minute intervals)
  - Minute dropdown: `[0, 15, 30, 45].map()` (15-minute intervals)

**Backend Implementation**:
- **Class**: `com.example.todoapp.controller.TaskAPIController`
- **Method**: `create(Task task, Long userId)`
- **Process**:
  1. `UserRepository.findById()` - Get user
  2. `task.setUser(user)` - Associate task with user
  3. Sets default timezone to UTC if not provided
  4. `TaskRepository.save()` - Persists to database
  5. **Calls Google Calendar Service**:
     - `GoogleCalendarService.createEventForTask(user, saved)`
  6. Returns 201 Created with task object
- **Services/Repositories Used**:
  - `com.example.todoapp.repository.UserRepository`
  - `com.example.todoapp.repository.TaskRepository`
  - `com.example.todoapp.service.GoogleCalendarService`
- **Model Classes**:
  - `com.example.todoapp.model.Task`
  - `com.example.todoapp.model.User`

**Frontend Flow After Success**:
1. Clears form fields
2. Calls `fetchTasks()` to refresh list
3. Task now appears in list with Google Calendar link

---

### 3. Update Task
**Endpoint**: `PUT /api/tasks/{id}?userId={userId}`

**Path Parameters**:
- `id`: Task ID
- `userId`: User ID

**Request Body**:
```json
{
  "title": "Updated task title",
  "startTime": "2026-01-04T21:00:00",
  "endTime": "2026-01-04T21:30:00",
  "completed": true,
  "priority": "HIGH"
}
```

**Response** (200 OK):
```json
{
  "id": 1,
  "title": "Updated task title",
  "startTime": "2026-01-04T21:00:00",
  "endTime": "2026-01-04T21:30:00",
  "completed": true,
  "priority": "HIGH"
}
```

**Frontend Implementation**:
- **File**: `frontend/src/pages/TaskList.jsx`
- **Function**: `handleEditTask(id, formData)`
- **Code**:
```javascript
const res = await fetch(`/api/tasks/${id}?userId=${user.id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(formData)
})
if (!res.ok) throw new Error('Failed to update task')
setEditingId(null)
fetchTasks()
```
- **State Setup**: `startEdit(task)` function parses datetime
  - Extracts date: `task.startTime.split('T')[0]`
  - Extracts time: `task.startTime.split('T')[1].substring(0, 5)`

**Backend Implementation**:
- **Class**: `com.example.todoapp.controller.TaskAPIController`
- **Method**: `update(Long id, Task updated, Long userId)`
- **Validation**:
  - Verifies task belongs to user via `filter(t -> t.getUser().getId().equals(user.getId()))`
  - Throws 400 if validation fails
- **Updates These Fields**:
  - `title`, `startTime`, `endTime`, `priority`, `completed`
- **Process**:
  1. Find task by ID
  2. Verify ownership (task.user.id == userId)
  3. Update fields from request
  4. `TaskRepository.save()` - Persist changes
  5. Return updated task
- **Classes Referenced**:
  - `com.example.todoapp.model.Task`
  - `com.example.todoapp.repository.TaskRepository`

---

### 4. Delete Task
**Endpoint**: `DELETE /api/tasks/{id}?userId={userId}`

**Response** (204 No Content)

**Frontend Implementation**:
- **File**: `frontend/src/pages/TaskList.jsx`
- **Function**: `handleDeleteTask(id)`
- **Code**:
```javascript
if (!confirm('Delete this task?')) return
const res = await fetch(`/api/tasks/${id}?userId=${user.id}`, {
    method: 'DELETE'
})
if (!res.ok) throw new Error('Failed to delete task')
fetchTasks()
```

**Backend Implementation**:
- **Class**: `com.example.todoapp.controller.TaskAPIController`
- **Method**: `delete(Long id, Long userId)`
- **Process**:
  1. Find task by ID
  2. Verify task belongs to user
  3. **Check if task has calendar event**:
     - If `task.getCalendarEventId() != null`:
       - Call `GoogleCalendarService.deleteEventForTask(user, existing)`
       - This removes event from Google Calendar
  4. `TaskRepository.deleteById(id)` - Delete from database
  5. Return 204 No Content
- **Services Used**:
  - `GoogleCalendarService.deleteEventForTask()` - Removes Google Calendar event
  - `TaskRepository.deleteById()` - Removes from database
- **Google Calendar Cleanup**:
  - Sends DELETE request to Google Calendar API
  - Uses `calendarEventId` to identify event
  - Requires valid OAuth2 token

---

## Google OAuth2 Integration

### Overview
TodoApp uses Google OAuth2 for secure authentication and Google Calendar API access. Tokens are stored in the User entity for background operations.

---

### OAuth2 Login Flow with Implementation Details

**Step 1: Frontend Initiates OAuth2 Login**
- **File**: `frontend/src/pages/Login.jsx`
- **Component Code**:
```javascript
<a href="/oauth2/authorization/google" className="btn btn-google">
  Sign in with Google
</a>
```
- **Action**: User clicks Google login button
- **Destination**: Vite proxy routes to `/oauth2/authorization/google`

**Step 2: Vite Proxy Routes to Spring Backend**
- **File**: `vite.config.js`
- **Configuration**:
```javascript
server: {
    proxy: {
        '/oauth2': 'http://localhost:8080',
        '/login/oauth2': 'http://localhost:8080'
    }
}
```
- **Result**: Request forwarded from `http://localhost:5173/oauth2/...` to `http://localhost:8080/oauth2/...`

**Step 3: Spring Security OAuth2 Client Initiates Authorization**
- **Class**: `com.example.todoapp.config.SecurityConfig`
- **Configuration**:
```java
.oauth2Login()
    .userInfoEndpoint()
    .oidcUserService(oidcUserService)
    .oauth2UserService(customOAuth2UserService)
```
- **Process**: Spring Security redirects to Google's OAuth2 authorization endpoint with scopes:
  - `openid`
  - `profile`
  - `email`
  - `https://www.googleapis.com/auth/calendar`

**Step 4: User Authenticates with Google**
- User logs into Google account
- User grants permission to TodoApp for:
  - Profile access (name, picture)
  - Email access
  - Google Calendar access

**Step 5: Google Redirects Back with Authorization Code**
- **Redirect URI**: `http://localhost:8080/login/oauth2/code/google`
- **Query Parameters**: `code=AUTH_CODE&state=STATE`

**Step 6: Spring Exchanges Code for Access Token**
- **Automatic Process**: Spring Security OAuth2 client handles token exchange
- **Google Token Endpoint**: `https://www.googleapis.com/oauth2/v4/token`

**Step 7: CustomOAuth2UserService Processes User**
- **Class**: `com.example.todoapp.config.CustomOAuth2UserService`
- **Method**: `loadUser(OAuth2UserRequest userRequest)`
- **Implementation**:
```java
@Override
public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
    // 1. Get user info from Google
    OAuth2User oAuth2User = super.loadUser(userRequest);
    
    // 2. Extract email, name, picture
    String email = oAuth2User.getAttribute("email");
    String name = oAuth2User.getAttribute("name");
    String picture = oAuth2User.getAttribute("picture");
    
    // 3. Get tokens from userRequest
    String accessToken = userRequest.getAccessToken().getTokenValue();
    String refreshToken = userRequest.getRefreshToken().getTokenValue();
    Instant tokenExpiry = userRequest.getAccessToken().getExpiresAt();
    
    // 4. Create or update user in database
    User user = userRepository.findByEmail(email)
        .map(existingUser -> {
            // Update existing user
            existingUser.setUsername(name);
            existingUser.setProfilePicture(picture);
            return existingUser;
        })
        .orElseGet(() -> {
            // Create new user
            User newUser = new User();
            newUser.setEmail(email);
            newUser.setUsername(name);
            newUser.setProfilePicture(picture);
            return newUser;
        });
    
    // 5. Store OAuth2 tokens in user for background operations
    user.setProviderAccessToken(accessToken);  // VARCHAR(2000)
    user.setProviderRefreshToken(refreshToken);  // VARCHAR(2000)
    user.setProviderTokenExpiry(tokenExpiry);  // For token refresh
    
    // 6. Save to database (auto-creates if new)
    userRepository.save(user);
    
    return user;
}
```
- **Services Used**:
  - `UserRepository.findByEmail()` - Look up by email
  - `UserRepository.save()` - Persist or update user
- **Token Storage Location**:
  - `com.example.todoapp.model.User` entity fields:
    - `providerAccessToken` - VARCHAR(2000) column
    - `providerRefreshToken` - VARCHAR(2000) column
    - `providerTokenExpiry` - Instant/Timestamp column

**Step 8: Spring Security Sets Authentication Context**
- **Framework**: Spring Security's `SecurityContextHolder`
- **Effect**: User available in `SecurityContextHolder.getContext().getAuthentication()` for subsequent API calls

**Step 9: Backend Redirects to Frontend**
- **Default Behavior**: Spring Security redirects to `/` or homepage
- **Frontend Receives**: User info, authentication established
- **Session Approach**: 
  - Option 1: Use Spring Session (server-side session cookies)
  - Option 2: Use JWT tokens (stateless)

**Step 10: User Can Now Access Protected Resources**
- All subsequent API calls include user context
- Google Calendar sync enabled automatically for new tasks
- OAuth2 tokens ready for use by GoogleCalendarService

---

### Configuration in application.properties

```properties
# Google OAuth2 Client Configuration
spring.security.oauth2.client.registration.google.client-id=${GOOGLE_CLIENT_ID}
spring.security.oauth2.client.registration.google.client-secret=${GOOGLE_CLIENT_SECRET}
spring.security.oauth2.client.registration.google.redirect-uri=http://localhost:8080/login/oauth2/code/google
spring.security.oauth2.client.registration.google.scope=openid,profile,email,https://www.googleapis.com/auth/calendar

# Google OAuth2 Provider Configuration
spring.security.oauth2.client.provider.google.authorization-uri=https://accounts.google.com/o/oauth2/v2/auth
spring.security.oauth2.client.provider.google.token-uri=https://www.googleapis.com/oauth2/v4/token
spring.security.oauth2.client.provider.google.user-info-uri=https://www.googleapis.com/oauth2/v2/userinfo
spring.security.oauth2.client.provider.google.user-name-attribute=email
```

---

### Token Management Architecture

**Token Storage in User Entity**:
- **Class**: `com.example.todoapp.model.User`
- **Fields**:
```java
@Column(name = "provider_access_token", length = 2000)
private String providerAccessToken;  // Current access token for API calls

@Column(name = "provider_refresh_token", length = 2000)
private String providerRefreshToken;  // Token to get new access tokens

@Column(name = "provider_token_expiry")
private Instant providerTokenExpiry;  // When access token expires
```

**Storage Rationale**:
1. **Immediate Use**: Access token available without OAuth2 context
2. **Background Operations**: Can create/delete calendar events without active user session
3. **Token Refresh**: Refresh token stored to get new access tokens when expired

**Token Retrieval in GoogleCalendarService**:
- **Class**: `com.example.todoapp.service.GoogleCalendarService`
- **Method**: `getAccessToken(User user)`
- **Logic**:
```java
private String getAccessToken(User user) {
    // Try OAuth2AuthorizedClient first (always fresh)
    OAuth2AuthorizedClient client = authorizedClientRepository.loadAuthorizedClient(
        "google", 
        authentication, 
        httpServletRequest
    );
    if (client != null && !isTokenExpired(client.getAccessToken())) {
        return client.getAccessToken().getTokenValue();
    }
    
    // Fall back to stored token
    if (user.getProviderAccessToken() != null) {
        // Check expiry
        if (Instant.now().isBefore(user.getProviderTokenExpiry())) {
            return user.getProviderAccessToken();
        } else {
            // Token expired, refresh
            refreshAccessToken(user);
            return user.getProviderAccessToken();
        }
    }
    
    return null;  // No valid token
}
```

**Automatic Token Refresh**:
- **Method**: `refreshAccessToken(User user)`
- **Process**:
```java
private void refreshAccessToken(User user) {
    // Call Google token endpoint
    String tokenUrl = "https://www.googleapis.com/oauth2/v4/token";
    Map<String, String> params = new HashMap<>();
    params.put("client_id", googleClientId);
    params.put("client_secret", googleClientSecret);
    params.put("refresh_token", user.getProviderRefreshToken());
    params.put("grant_type", "refresh_token");
    
    // POST to Google
    ResponseEntity<Map> response = restTemplate.postForEntity(tokenUrl, params, Map.class);
    
    if (response.getStatusCode() == HttpStatus.OK) {
        String newAccessToken = response.getBody().get("access_token").toString();
        Instant newExpiry = Instant.now().plus(Duration.ofSeconds(3600));
        
        // Update user in database
        user.setProviderAccessToken(newAccessToken);
        user.setProviderTokenExpiry(newExpiry);
        userRepository.save(user);
    }
}
```

---

### Vite Proxy Configuration

**vite.config.js**:
```javascript
server: {
    proxy: {
        '/oauth2': 'http://localhost:8080',
        '/login/oauth2': 'http://localhost:8080',
        '/api': 'http://localhost:8080'
    }
}
```

This ensures OAuth2 redirects work correctly during development.

---

## Google Calendar Integration

### Overview
When a task is created or updated with specific start/end times, the app automatically syncs with the user's Google Calendar. Events are created with proper timezone support.

---

### Calendar Event Creation Flow

**Complete Flow from Frontend to Google Calendar**:

#### Step 1: User Creates Task in Frontend
- **File**: `frontend/src/pages/TaskList.jsx`
- **Component State**:
```javascript
const [newTask, setNewTask] = useState({
    title: '',
    startDate: '',
    startTime: '',
    endDate: '',
    endTime: ''
})
```
- **User Input**: Selects date and time from separate dropdowns (15-minute intervals for minutes)

#### Step 2: Frontend Validates and Sends to Backend
- **Function**: `handleAddTask(e)`
- **Validation**:
```javascript
if (endDateTime <= startDateTime) {
    setError('End time must be after start time')
    return
}
```
- **Timezone Detection**:
```javascript
const timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone
// Example: "Europe/Sofia", "America/New_York", "UTC"
```
- **API Call**:
```javascript
const res = await fetch(`/api/tasks?userId=${user.id}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
        title: newTask.title,
        startTime: `${newTask.startDate}T${newTask.startTime}`,
        endTime: `${newTask.endDate}T${newTask.endTime}`,
        timeZone: timeZone,
        priority: 'MEDIUM',
        completed: false
    })
})
```

#### Step 3: Backend Task Controller Receives Request
- **Class**: `com.example.todoapp.controller.TaskAPIController`
- **Method**: `create(Task task, Long userId)`
- **Initial Processing**:
```java
@PostMapping
public ResponseEntity<?> create(@RequestBody Task task, @RequestParam Long userId) {
    try {
        // 1. Get user
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        // 2. Associate task with user
        task.setUser(user);
        
        // 3. Save to database
        Task saved = taskRepository.save(task);
        
        // 4. IMMEDIATELY call Google Calendar service
        googleCalendarService.createEventForTask(user, saved);
        
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    } catch (Exception e) {
        return ResponseEntity.badRequest().body("Error: " + e.getMessage());
    }
}
```

#### Step 4: GoogleCalendarService Retrieves Access Token
- **Class**: `com.example.todoapp.service.GoogleCalendarService`
- **Method**: `createEventForTask(User user, Task task)`
- **Token Retrieval Logic**:
```java
public void createEventForTask(User user, Task task) throws Exception {
    // Get valid access token
    String accessToken = getValidAccessToken(user);
    
    if (accessToken == null) {
        // User hasn't authorized Google Calendar access
        logger.warn("No Google Calendar access token for user " + user.getId());
        return;
    }
    
    // Continue with event creation...
}

private String getValidAccessToken(User user) {
    // Try OAuth2AuthorizedClient first
    try {
        OAuth2AuthorizedClient client = getAuthorizedClient(user);
        if (client != null) {
            OAuth2AccessToken token = client.getAccessToken();
            if (!isTokenExpired(token)) {
                return token.getTokenValue();
            }
        }
    } catch (Exception e) {
        logger.debug("OAuth2AuthorizedClient not available, using stored token");
    }
    
    // Fall back to stored token
    if (user.getProviderAccessToken() != null) {
        if (isTokenValid(user)) {
            return user.getProviderAccessToken();
        } else if (user.getProviderRefreshToken() != null) {
            // Refresh token
            refreshAccessToken(user);
            return user.getProviderAccessToken();
        }
    }
    
    return null;
}
```

#### Step 5: GoogleCalendarService Calls Google Calendar API v3
- **Endpoint**: `https://www.googleapis.com/calendar/v3/calendars/primary/events`
- **Method**: POST
- **Request Headers**:
```
Authorization: Bearer {accessToken}
Content-Type: application/json
```
- **Request Body Construction**:
```java
Map<String, Object> event = new LinkedHashMap<>();
event.put("summary", task.getTitle());

// Start time with timezone
Map<String, String> start = new LinkedHashMap<>();
start.put("dateTime", task.getStartTime().toString());  // ISO format: 2026-01-04T20:00:00
start.put("timeZone", task.getTimeZone());  // e.g., "Europe/Sofia"
event.put("start", start);

// End time with timezone
Map<String, String> end = new LinkedHashMap<>();
end.put("dateTime", task.getEndTime().toString());
end.put("timeZone", task.getTimeZone());
event.put("end", end);

// Make HTTP POST request
RestTemplate restTemplate = new RestTemplate();
HttpHeaders headers = new HttpHeaders();
headers.setBearerAuth(accessToken);
headers.setContentType(MediaType.APPLICATION_JSON);

HttpEntity<Map<String, Object>> request = new HttpEntity<>(event, headers);
ResponseEntity<Map> response = restTemplate.postForEntity(
    "https://www.googleapis.com/calendar/v3/calendars/primary/events",
    request,
    Map.class
);
```

#### Step 6: Google Calendar API Returns Event ID
- **Response Status**: 200 OK
- **Response Body**:
```json
{
    "id": "7hmea1a2c3d4e5f6g7h8i9j0k",
    "summary": "Do dishes",
    "start": {
        "dateTime": "2026-01-04T20:00:00",
        "timeZone": "Europe/Sofia"
    },
    "end": {
        "dateTime": "2026-01-04T20:30:00",
        "timeZone": "Europe/Sofia"
    },
    "htmlLink": "https://calendar.google.com/calendar/u/0/r/eventedit/..."
}
```

#### Step 7: Backend Stores Calendar Event ID
- **Process**:
```java
if (response.getStatusCode() == HttpStatus.OK) {
    Map<String, Object> body = response.getBody();
    String calendarEventId = (String) body.get("id");
    
    // Store in task
    task.setCalendarEventId(calendarEventId);
    taskRepository.save(task);
    
    logger.info("Google Calendar event created: " + calendarEventId);
}
```
- **Database Storage**: `calendarEventId` field in Task entity

#### Step 8: Frontend Receives Task with Calendar Link
- **Response Sent to Frontend**:
```json
{
    "id": 1,
    "title": "Do dishes",
    "startTime": "2026-01-04T20:00:00",
    "endTime": "2026-01-04T20:30:00",
    "timeZone": "Europe/Sofia",
    "calendarEventId": "7hmea1a2c3d4e5f6g7h8i9j0k",
    "completed": false
}
```
- **Frontend Display**: Task now shows in TaskList with calendar link

---

### Calendar Event Deletion Flow

**When User Deletes Task**:

#### Step 1: Frontend Initiates Delete
- **File**: `frontend/src/pages/TaskList.jsx`
- **Function**: `handleDeleteTask(id)`
- **Code**:
```javascript
if (!confirm('Delete this task?')) return

const res = await fetch(`/api/tasks/${id}?userId=${user.id}`, {
    method: 'DELETE'
})
if (!res.ok) throw new Error('Failed to delete task')

// Refresh task list
fetchTasks()
```

#### Step 2: Backend Task Controller Receives Delete
- **Class**: `com.example.todoapp.controller.TaskAPIController`
- **Method**: `delete(Long id, Long userId)`
- **Code**:
```java
@DeleteMapping("/{id}")
public ResponseEntity<?> delete(@PathVariable Long id, @RequestParam Long userId) {
    try {
        // 1. Find the task
        Task existing = taskRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        
        // 2. Verify user owns this task
        if (!existing.getUser().getId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body("You don't have permission to delete this task");
        }
        
        // 3. Get user for Google Calendar cleanup
        User user = existing.getUser();
        
        // 4. Delete from Google Calendar if event exists
        if (existing.getCalendarEventId() != null && !existing.getCalendarEventId().isEmpty()) {
            googleCalendarService.deleteEventForTask(user, existing);
        }
        
        // 5. Delete task from database
        taskRepository.deleteById(id);
        
        return ResponseEntity.noContent().build();  // 204 No Content
    } catch (Exception e) {
        return ResponseEntity.badRequest().body("Error: " + e.getMessage());
    }
}
```

#### Step 3: GoogleCalendarService Deletes Calendar Event
- **Class**: `com.example.todoapp.service.GoogleCalendarService`
- **Method**: `deleteEventForTask(User user, Task task)`
- **Code**:
```java
public void deleteEventForTask(User user, Task task) {
    try {
        String accessToken = getValidAccessToken(user);
        if (accessToken == null) {
            logger.warn("Cannot delete calendar event: no access token");
            return;
        }
        
        String eventId = task.getCalendarEventId();
        String url = "https://www.googleapis.com/calendar/v3/calendars/primary/events/" + eventId;
        
        // Make DELETE request
        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        
        HttpEntity<?> request = new HttpEntity<>(headers);
        
        try {
            restTemplate.exchange(
                url,
                HttpMethod.DELETE,
                request,
                Void.class
            );
            logger.info("Google Calendar event deleted: " + eventId);
        } catch (HttpClientErrorException.Unauthorized e) {
            // Token expired, refresh and retry
            if (user.getProviderRefreshToken() != null) {
                refreshAccessToken(user);
                accessToken = user.getProviderAccessToken();
                headers.setBearerAuth(accessToken);
                request = new HttpEntity<>(headers);
                restTemplate.exchange(url, HttpMethod.DELETE, request, Void.class);
            }
        }
    } catch (Exception e) {
        logger.error("Failed to delete Google Calendar event", e);
    }
}
```

#### Step 4: Google Calendar API Confirms Deletion
- **Response**: 204 No Content (successful deletion)
- **Result**: Event removed from user's Google Calendar

---

### Timezone Support

**Why Timezone Matters**:
- Without timezone, Google Calendar interprets time as UTC
- With timezone, event appears in user's local time

**Timezone Detection on Frontend**:
- **File**: `frontend/src/pages/TaskList.jsx`
- **Code**:
```javascript
const timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone
// Returns user's system timezone, e.g., "Europe/Sofia", "America/New_York"
```

**Timezone Storage**:
- **Model**: `com.example.todoapp.model.Task`
- **Field**: `private String timeZone;`
- **Example Values**: "Europe/Sofia", "UTC", "America/Los_Angeles"

**Timezone Usage in Calendar API**:
- **In Request**: Both start and end times include `timeZone` field
- **Behavior**: Google Calendar uses this to display event in user's local time
- **Example**:
```json
"start": {
    "dateTime": "2026-01-04T20:00:00",
    "timeZone": "Europe/Sofia"  // Event shown as 20:00 Sofia time
}
```

---

### Error Handling

**401 Unauthorized (Token Expired)**:
```java
catch (HttpClientErrorException.Unauthorized e) {
    // Attempt to refresh token
    refreshAccessToken(user);
    // Retry operation with new token
}
```

**No Access Token Available**:
```java
if (accessToken == null) {
    logger.warn("Calendar operation skipped: user not authorized");
    // Continue without calendar sync
    return;
}
```

**Network Errors**:
```java
catch (Exception e) {
    logger.error("Google Calendar API error", e);
    // Log but don't fail task operation
}
```

---

## Frontend-Backend Communication Flow

### Complete Task Creation Flow with Class Details

```
┌─────────────────────────────────────────────────────────────┐
│                     FRONTEND (React)                         │
├─────────────────────────────────────────────────────────────┤
│ File: frontend/src/pages/TaskList.jsx                        │
│ Component: TaskList                                          │
│                                                               │
│ 1. User fills task form                                      │
│    - Title input: input type="text"                          │
│    - Start Date: input type="date"                           │
│    - Start Hours: select with values 0-23                    │
│    - Start Minutes: select with values [0,15,30,45]          │
│    - Similar for end time                                    │
│                                                               │
│ 2. handleAddTask(e) function:                                │
│    - Validates all fields filled                             │
│    - Validates endTime > startTime                           │
│    - Detects timezone: Intl.DateTimeFormat()...              │
│    - Constructs ISO datetime strings                         │
│                                                               │
│ 3. Calls fetch() API:                                        │
│    const res = await fetch(                                  │
│      `/api/tasks?userId=${user.id}`,                         │
│      { method: 'POST', ... }                                 │
│    )                                                          │
│                                                               │
└─────────────────────────────────────────────────────────────┘
                            │ (HTTP POST)
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                  Vite Dev Server (Port 5173)                │
│                   (Proxy Configuration)                      │
├─────────────────────────────────────────────────────────────┤
│ File: vite.config.js                                         │
│ Configuration:                                               │
│   server: {                                                  │
│     proxy: {                                                 │
│       '/api': 'http://localhost:8080'                        │
│     }                                                         │
│   }                                                           │
│                                                               │
│ Routes /api/tasks → http://localhost:8080/api/tasks          │
└─────────────────────────────────────────────────────────────┘
                            │ (HTTP POST)
                            ▼
┌─────────────────────────────────────────────────────────────┐
│             BACKEND (Spring Boot, Port 8080)                │
├─────────────────────────────────────────────────────────────┤
│                                                               │
│ ┌─────────────────────────────────────────────────┐         │
│ │ TaskAPIController.create()                      │         │
│ │ File: src/main/java/.../controller/             │         │
│ │       TaskAPIController.java                    │         │
│ ├─────────────────────────────────────────────────┤         │
│ │                                                  │         │
│ │ 1. Method Signature:                            │         │
│ │    public ResponseEntity<?> create(              │         │
│ │      @RequestBody Task task,                    │         │
│ │      @RequestParam Long userId)                 │         │
│ │                                                  │         │
│ │ 2. Get User:                                    │         │
│ │    User user = userRepository.findById(userId)  │         │
│ │    .orElseThrow(→ ResourceNotFoundException)     │         │
│ │                                                  │         │
│ │    Classes Used:                                │         │
│ │    - com.example.todoapp.repository.             │         │
│ │      UserRepository                             │         │
│ │    - com.example.todoapp.model.User             │         │
│ │                                                  │         │
│ │ 3. Associate Task with User:                    │         │
│ │    task.setUser(user)                           │         │
│ │    task.setTimeZone(task.getTimeZone() != null? │         │
│ │      : "UTC")                                   │         │
│ │                                                  │         │
│ │ 4. Save to Database:                            │         │
│ │    Task saved = taskRepository.save(task)       │         │
│ │    - Executes INSERT SQL via Hibernate          │         │
│ │    - Returns task with generated ID             │         │
│ │                                                  │         │
│ │    Classes Used:                                │         │
│ │    - com.example.todoapp.repository.             │         │
│ │      TaskRepository                             │         │
│ │    - com.example.todoapp.model.Task             │         │
│ │                                                  │         │
│ └─────────────────────────────────────────────────┘         │
│              │                                               │
│              └──────────────────────────┐                    │
│                                         ▼                    │
│ ┌─────────────────────────────────────────────────┐         │
│ │ GoogleCalendarService.createEventForTask()      │         │
│ │ File: src/main/java/.../service/                │         │
│ │       GoogleCalendarService.java                │         │
│ ├─────────────────────────────────────────────────┤         │
│ │                                                  │         │
│ │ 1. Get Access Token:                            │         │
│ │    String token = getValidAccessToken(user)     │         │
│ │    - Tries OAuth2AuthorizedClient first         │         │
│ │    - Falls back to user.getProviderAccessToken()│         │
│ │    - Checks token expiry, refreshes if needed   │         │
│ │                                                  │         │
│ │ 2. Construct Calendar Event JSON:               │         │
│ │    - summary = task.getTitle()                  │         │
│ │    - start.dateTime = task.getStartTime()       │         │
│ │    - start.timeZone = task.getTimeZone()        │         │
│ │    - end.dateTime = task.getEndTime()           │         │
│ │    - end.timeZone = task.getTimeZone()          │         │
│ │                                                  │         │
│ │ 3. HTTP POST to Google:                         │         │
│ │    URL: https://www.googleapis.com/calendar/    │         │
│ │         v3/calendars/primary/events             │         │
│ │    Headers:                                      │         │
│ │    - Authorization: Bearer {token}              │         │
│ │    - Content-Type: application/json             │         │
│ │                                                  │         │
│ │    Classes Used:                                │         │
│ │    - org.springframework.web.client.             │         │
│ │      RestTemplate                               │         │
│ │    - org.springframework.http.                   │         │
│ │      HttpHeaders, HttpEntity, HttpStatus        │         │
│ │                                                  │         │
│ │ 4. Parse Response:                              │         │
│ │    String eventId = response.get("id").         │         │
│ │      toString()                                 │         │
│ │                                                  │         │
│ │ 5. Store Event ID:                              │         │
│ │    task.setCalendarEventId(eventId)             │         │
│ │    taskRepository.save(task)                    │         │
│ │                                                  │         │
│ │ 6. Error Handling:                              │         │
│ │    catch (HttpClientErrorException              │         │
│ │      .Unauthorized e) {                         │         │
│ │      refreshAccessToken(user)                   │         │
│ │      // Retry operation                         │         │
│ │    }                                             │         │
│ │                                                  │         │
│ └─────────────────────────────────────────────────┘         │
│                                                               │
│ 5. Return 201 Created Response:                             │
│    return ResponseEntity.status(                             │
│      HttpStatus.CREATED).body(saved)                         │
│                                                               │
└─────────────────────────────────────────────────────────────┘
                            │ (HTTP 201 + JSON Body)
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                Backend Response JSON                         │
├─────────────────────────────────────────────────────────────┤
│ HTTP Status: 201 Created                                     │
│ Content-Type: application/json                               │
│                                                               │
│ {                                                            │
│   "id": 42,                                                 │
│   "title": "Do dishes",                                     │
│   "startTime": "2026-01-04T20:00:00",                       │
│   "endTime": "2026-01-04T20:30:00",                         │
│   "timeZone": "Europe/Sofia",                               │
│   "calendarEventId": "abc123def456xyz",                     │
│   "completed": false,                                       │
│   "priority": "MEDIUM"                                      │
│ }                                                            │
│                                                               │
│ Serialized via: Jackson (Spring default JSON mapper)         │
│ DTO Used: Task entity (auto-serialized)                     │
│                                                               │
└─────────────────────────────────────────────────────────────┘
                            │ (HTTP Response)
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                     FRONTEND (React)                         │
├─────────────────────────────────────────────────────────────┤
│ File: frontend/src/pages/TaskList.jsx                        │
│                                                               │
│ 1. Receive response in handleAddTask():                      │
│    const res = await fetch(...)                              │
│    if (res.status === 201) {                                 │
│      const created = await res.json()                        │
│      // Handle success                                       │
│    }                                                          │
│                                                               │
│ 2. Update Component State:                                   │
│    - Clear form fields:                                      │
│      setNewTask({ title: '', startDate: '', ... })          │
│    - Show success message                                    │
│                                                               │
│ 3. Refresh Task List:                                        │
│    fetchTasks()                                              │
│    - GET /api/tasks?userId={user.id}                         │
│    - Re-fetches all tasks from backend                       │
│                                                               │
│ 4. Update Task List Display:                                 │
│    - Maps tasks array in JSX:                                │
│      tasks.map(task => <TaskItem key={task.id} ... />)       │
│    - New task now visible in UI                              │
│    - Shows: "Do dishes" (20:00-20:30, Europe/Sofia)         │
│                                                               │
│ 5. Task has Calendar Link:                                   │
│    - task.calendarEventId is not null                        │
│    - Could display Google Calendar link in future            │
│                                                               │
└─────────────────────────────────────────────────────────────┘
```

---

### Database Flow (SQL Operations)

**Task Creation SQL** (Generated by Hibernate):

```sql
-- 1. Check if user exists
SELECT * FROM users WHERE id = 1;

-- 2. Insert task (auto-generated ID by sequence)
INSERT INTO tasks (
  title, 
  start_time, 
  end_time, 
  time_zone, 
  user_id, 
  completed, 
  priority,
  calendar_event_id
) VALUES (
  'Do dishes',
  '2026-01-04 20:00:00',
  '2026-01-04 20:30:00',
  'Europe/Sofia',
  1,
  false,
  'MEDIUM',
  NULL  -- Will be updated after Google Calendar response
);

-- 3. Update task with calendar event ID (after Google API returns)
UPDATE tasks 
SET calendar_event_id = 'abc123def456' 
WHERE id = 42;
```

**Classes Involved**:
- `org.hibernate.ORM` - SQL generation
- `org.springframework.data.jpa.repository.JpaRepository` - Repository pattern
- `javax.persistence.Entity` - ORM mapping
- `java.time.LocalDateTime` - TIMESTAMP column mapping                                    │
│     "Do dishes: 2026-01-04 20:00 - 20:30"                   │
│  5. User can see event in Google Calendar ✓                 │
│                                                               │
└─────────────────────────────────────────────────────────────┘
```

---

## Key Classes Reference Guide

### Backend Controller Classes

**AuthApiController** (`com.example.todoapp.controller.AuthApiController`)
- **Location**: `src/main/java/com/example/todoapp/controller/AuthApiController.java`
- **Methods**:
  - `register(RegisterRequest request)` - POST /api/auth/register
  - `login(LoginRequest request)` - POST /api/auth/login
  - `getCurrentUser()` - GET /api/auth/user
  - `updateProfile(Map<String, String> request)` - PUT /api/auth/profile
  - `changePassword(Map<String, String> request)` - POST /api/auth/change-password
- **Dependencies**: UserService, AuthenticationManager, SecurityContextHolder

**TaskAPIController** (`com.example.todoapp.controller.TaskAPIController`)
- **Location**: `src/main/java/com/example/todoapp/controller/TaskAPIController.java`
- **Methods**:
  - `getAll(Long userId)` - GET /api/tasks
  - `create(Task task, Long userId)` - POST /api/tasks
  - `update(Long id, Task updated, Long userId)` - PUT /api/tasks/{id}
  - `delete(Long id, Long userId)` - DELETE /api/tasks/{id}
- **Key Feature**: All CRUD operations integrate with GoogleCalendarService for event sync
- **Dependencies**: TaskRepository, UserRepository, GoogleCalendarService

### Backend Service Classes

**UserService** (`com.example.todoapp.service.UserService`)
- **Location**: `src/main/java/com/example/todoapp/service/UserService.java`
- **Key Methods**:
  - `register(String username, String rawPassword, String email)` - User creation
  - `verifyPassword(User user, String rawPassword)` - BCrypt password check
  - `updatePassword(User user, String newRawPassword)` - Password hashing and update
  - `save(User user)` - Generic user persistence
- **Security**: Uses PasswordEncoder (BCrypt) for all password operations
- **Dependencies**: UserRepository, PasswordEncoder, JavaMailSender (optional)

**GoogleCalendarService** (`com.example.todoapp.service.GoogleCalendarService`)
- **Location**: `src/main/java/com/example/todoapp/service/GoogleCalendarService.java`
- **Core Methods**:
  - `createEventForTask(User user, Task task)` - Creates calendar event
  - `deleteEventForTask(User user, Task task)` - Deletes calendar event
  - `getValidAccessToken(User user)` - Retrieves/refreshes OAuth2 token
  - `refreshAccessToken(User user)` - Token refresh from Google
- **API Integration**: Calls https://www.googleapis.com/calendar/v3/calendars/primary/events
- **Error Handling**: Automatic retry on 401 with token refresh
- **Dependencies**: RestTemplate, UserRepository, Task/User models

### Backend Configuration Classes

**SecurityConfig** (`com.example.todoapp.config.SecurityConfig`)
- **Location**: `src/main/java/com/example/todoapp/config/SecurityConfig.java`
- **Responsibilities**:
  - OAuth2 login configuration
  - HTTP security setup
  - CORS configuration
- **Key Configuration**:
  - OAuth2 client registration for Google
  - Scopes: openid, profile, email, calendar
  - User service customization

**CustomOAuth2UserService** (`com.example.todoapp.config.CustomOAuth2UserService`)
- **Location**: `src/main/java/com/example/todoapp/config/CustomOAuth2UserService.java`
- **Key Method**:
  - `loadUser(OAuth2UserRequest userRequest)` - Creates/updates user from Google
- **Process**:
  1. Extracts user info (email, name, picture)
  2. Creates new user or updates existing
  3. Stores OAuth2 tokens in database
  4. Returns OAuth2User object
- **Dependencies**: UserRepository, super.loadUser()

### Backend Model/Entity Classes

**User** (`com.example.todoapp.model.User`)
- **Location**: `src/main/java/com/example/todoapp/model/User.java`
- **Key Fields**:
  - `id` - Primary key
  - `username` - User's display name
  - `email` - Unique email
  - `password` - BCrypt hashed password (null for OAuth2-only users)
  - `providerAccessToken` - Google OAuth2 access token (VARCHAR 2000)
  - `providerRefreshToken` - Google refresh token (VARCHAR 2000)
  - `providerTokenExpiry` - Token expiration time
  - `theme` - Light/Dark mode preference
  - `profilePicture` - URL to profile picture
- **Relationships**: @OneToMany with Task entity

**Task** (`com.example.todoapp.model.Task`)
- **Location**: `src/main/java/com/example/todoapp/model/Task.java`
- **Key Fields**:
  - `id` - Primary key
  - `title` - Task title
  - `startTime` - LocalDateTime (TIMESTAMP column)
  - `endTime` - LocalDateTime (TIMESTAMP column)
  - `timeZone` - String (e.g., "Europe/Sofia")
  - `completed` - Boolean flag
  - `priority` - Priority level (ENUM)
  - `calendarEventId` - Google Calendar event ID
  - `user` - @ManyToOne relationship to User
- **Database**: start_time, end_time stored as TIMESTAMP (added in Migration V5)

### Backend Repository Classes

**UserRepository** (`com.example.todoapp.repository.UserRepository`)
- **Extends**: JpaRepository<User, Long>
- **Key Methods**:
  - `findByEmail(String email)` - OAuth2 user lookup
  - `findByUsername(String username)` - Login user lookup
  - `findById(Long id)` - Get user by ID

**TaskRepository** (`com.example.todoapp.repository.TaskRepository`)
- **Extends**: JpaRepository<Task, Long>
- **Custom Methods**:
  - `findAllByUser(User user)` - Get all tasks for user
  - `deleteById(Long id)` - Delete task
  - Standard CRUD operations

### Frontend Component Classes/Files

**App.jsx** (`frontend/src/App.jsx`)
- **Responsibilities**: Root component, authentication handling, theme management
- **Key State**: user, theme
- **Hooks**: useEffect for auth check, useSearchParams for OAuth callback

**TaskList.jsx** (`frontend/src/pages/TaskList.jsx`)
- **Location**: `frontend/src/pages/TaskList.jsx`
- **State**:
  - `tasks` - Array of task objects
  - `newTask` - Form input for new task
  - `editingId` - Currently editing task ID
- **Key Functions**:
  - `fetchTasks()` - GET /api/tasks
  - `handleAddTask(e)` - POST /api/tasks
  - `handleEditTask(id, formData)` - PUT /api/tasks/{id}
  - `handleDeleteTask(id)` - DELETE /api/tasks/{id}
- **Features**:
  - Date/time dropdowns (15-minute intervals)
  - Timezone auto-detection
  - End time validation (> start time)
  - Real-time task list update

**Login.jsx** (`frontend/src/pages/Login.jsx`)
- **Key Features**:
  - Google OAuth2 link: `/oauth2/authorization/google`
  - Username/password login form
  - Register link to Registration page

**Register.jsx** (`frontend/src/pages/Register.jsx`)
- **Key Features**:
  - User registration form
  - Password confirmation validation
  - POST /api/auth/register

**Profile.jsx** (`frontend/src/pages/Profile.jsx`)
- **Location**: `frontend/src/pages/Profile.jsx`
- **Features**:
  - Display user information from localStorage
  - Profile update form (username, email)
  - Password change form with old password verification
  - PUT /api/auth/profile and POST /api/auth/change-password calls

**Navigation.jsx** (`frontend/src/components/Navigation.jsx`)
- **Features**:
  - Theme toggle button
  - Profile navigation button
  - Tasks list navigation
  - Logout button
- **Props**: `onThemeToggle` callback

### Frontend Utility Files

**vite.config.js** (`vite.config.js`)
- **Proxy Routes**:
  ```javascript
  '/api': 'http://localhost:8080'
  '/oauth2': 'http://localhost:8080'
  '/login/oauth2': 'http://localhost:8080'
  ```

---

## Error Handling

### Common Errors and Fixes

#### 401 Unauthorized on Task Fetch
**Cause**: Session lost or user not authenticated
**Fix**: Frontend redirects to login page

#### 400 Bad Request on Task Creation
**Cause**: End time before start time
**Fix**: Frontend validation prevents this; backend also validates

#### 500 Error on Calendar Event Creation
**Cause**: Google OAuth2 token expired/revoked
**Fix**: Backend attempts token refresh, falls back to stored token

#### CORS Error on Frontend
**Cause**: Frontend and backend on different origins without proxy
**Fix**: Ensure Vite proxy routes are configured correctly

---

## Database Schema

### Users Table
```sql
CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(255),
    password VARCHAR(255),
    email VARCHAR(255),
    auth_provider VARCHAR(50),
    provider_access_token VARCHAR(2000),
    provider_refresh_token VARCHAR(2000),
    provider_token_expiry TIMESTAMP,
    created_date TIMESTAMP,
    theme VARCHAR(50)
);
```

### Tasks Table
```sql
CREATE TABLE tasks (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255),
    completed BOOLEAN,
    start_time TIMESTAMP,
    end_time TIMESTAMP,
    time_zone VARCHAR(50),
    priority VARCHAR(50),
    calendar_event_id VARCHAR(255),
    user_id BIGINT REFERENCES users(id)
);
```

---

## Summary

This documentation covers:
- ✓ All REST API endpoints with request/response examples
- ✓ Complete Google OAuth2 integration flow from frontend to backend
- ✓ Google Calendar event creation and deletion
- ✓ Token management and refresh handling
- ✓ Frontend-backend communication patterns
- ✓ Database schema and error handling
- ✓ Complete class reference guide with file paths and methods
- ✓ Key dependencies and relationships between components

### For Implementation Reference

**Backend Classes to Review**:
1. `AuthApiController.java` - Authentication endpoints
2. `TaskAPIController.java` - Task management CRUD
3. `GoogleCalendarService.java` - Calendar API integration
4. `CustomOAuth2UserService.java` - OAuth2 user processing
5. `SecurityConfig.java` - Spring Security configuration
6. `User.java` and `Task.java` - Entity models

**Frontend Components to Review**:
1. `TaskList.jsx` - Main task management UI
2. `Login.jsx` - OAuth2 integration point
3. `Profile.jsx` - User profile and password management
4. `App.jsx` - Root component and authentication
5. `Navigation.jsx` - Application navigation

**Configuration Files**:
1. `application.properties` - Google OAuth2 credentials
2. `pom.xml` - Maven dependencies
3. `vite.config.js` - Frontend proxy routes
4. Database migrations `V1-V6.sql` - Schema evolution

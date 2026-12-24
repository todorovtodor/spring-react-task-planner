# Task Planner API Documentation

Base URL (development): `http://localhost:8080`. The frontend on `http://localhost:5173` (Vite dev server, or nginx under Docker Compose) proxies `/api`, `/oauth2` and `/login/oauth2` to it, so the browser uses a single origin.

Interactive docs: Swagger UI at `/swagger-ui.html` (requires a logged-in session).

## Conventions

- JSON in, JSON out. Dates are ISO-8601 local date-times (`2026-01-17T09:00:00`); the zone is sent separately in `timeZone`.
- **Authentication = session cookie** (`JSESSIONID`, HttpOnly, SameSite=Lax) issued by login. Browsers send it automatically; other clients must keep the cookie.
- Only `POST /api/auth/register`, `POST /api/auth/login` and the OAuth2 endpoints are public. Any other `/api/**` call without a session returns `401 {"message":"Unauthorized"}`.
- **The user is never passed in the request.** Endpoints act on the logged-in user.
- E-mails are unique ignoring case.
- Client errors have the shape `{"message": "..."}`:

| Status | When |
|--------|------|
| 400 | Malformed JSON, unknown enum value, validation failed (`field: reason; ...`), or a business rule was violated (including a taken username/e-mail on registration) |
| 401 | Not logged in, or wrong credentials on login |
| 404 | Task does not exist **or belongs to another user** (deliberately indistinguishable), or unknown `/api` path |
| 409 | Profile update collides with an existing username/e-mail, or a write conflicts with existing data |

## Authentication

### `POST /api/auth/register`

```json
{ "username": "john_doe", "email": "john@example.com", "password": "secret123" }
```

Username 3-50 characters, valid e-mail, password at least 6 characters, username and e-mail must be unused. Sends a welcome e-mail if SMTP is configured.

`201 Created`
```json
{ "id": 1, "username": "john_doe", "email": "john@example.com", "authProvider": "LOCAL",
  "googleConnected": false, "createdDate": "2026-01-17T09:00:00", "message": "Registration successful" }
```

### `POST /api/auth/login`

```json
{ "email": "john@example.com", "password": "secret123" }
```

The e-mail is matched ignoring case. `200 OK` returns the same user object (message `Login successful`) and sets the session cookie. Wrong password and unknown e-mail both return `401 {"message":"Invalid email or password"}`.

### `GET /api/auth/me`

Returns the logged-in user (works for both local and Google logins). `401` if there is no session. The frontend calls this on start-up to learn who is logged in.

### `PUT /api/auth/profile`

```json
{ "username": "new_name", "email": "new@example.com" }
```

Both fields are optional. Returns the updated user. If the username changes, the session is re-issued under the new name.

### `POST /api/auth/change-password`

```json
{ "oldPassword": "secret123", "newPassword": "evenBetter456" }
```

`400` if the current password is wrong or the new one is shorter than 6 characters. Accounts created through Google have no password, so they cannot use this.

### `POST /api/auth/logout`

Invalidates the session and removes the cookie. `200`.

## Settings

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/settings` | `{ "username", "email", "theme" }` |
| PUT | `/api/settings/theme` | body `{ "theme": "LIGHT" \| "DARK" }` |

## Tasks

Task object:

```json
{
  "id": 12,
  "title": "Dentist",
  "completed": false,
  "startTime": "2026-01-17T09:00:00",
  "endTime": "2026-01-17T10:00:00",
  "timeZone": "Europe/Sofia",
  "priority": "MEDIUM"
}
```

`title` is required (max 255). `priority` is `LOW`, `MEDIUM` (default) or `HIGH`. `timeZone` must be a known IANA zone and defaults to `UTC`. If both times are given, `endTime` must be after `startTime`. `id` in a request body is ignored.

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/tasks` | Tasks of the logged-in user, ordered by `startTime` |
| POST | `/api/tasks` | Create; `201` with `Location: /api/tasks/{id}` |
| PUT | `/api/tasks/{id}` | Update title, times, time zone, completed, priority. Priority and time zone are kept if omitted; omitted times are cleared |
| DELETE | `/api/tasks/{id}` | Delete; `204` |

For `PUT`/`DELETE` on a task that is not yours the answer is `404`.

## Google sign-in (OAuth2 / OpenID Connect)

1. The SPA sends the browser to `/oauth2/authorization/google`.
2. Spring redirects to Google with scopes `openid profile email https://www.googleapis.com/auth/calendar`, `access_type=offline` and `prompt=consent` (set through the `authorization-uri` property).
3. Google redirects back to `/login/oauth2/code/google`. `CustomOidcUserService` finds or creates the local user by Google `sub` (see [account linking](AUTHENTICATION.md#account-linking)), and Spring stores the access and refresh tokens in `oauth2_authorized_client`.
4. Spring creates the normal server session and redirects the browser to the frontend (`APP_FRONTEND_URL`). On failure it redirects to `/login?error=account_exists` (the e-mail belongs to another account) or `/login?error=oauth2_failed`.
5. The SPA calls `GET /api/auth/me`; no user data travels in the redirect URL.

## Google Calendar sync

Task requests never wait for Google. A change is saved together with an outbox entry, and a job sends it within seconds:

| State of the task | Calendar call |
|-------------------|---------------|
| has a `startTime` | `PUT /calendar/v3/calendars/primary/events/{eventId}`; if Google answers `404`, `POST .../events` with the same id |
| deleted, or `startTime` cleared | `DELETE .../events/{eventId}` (an event that is already gone counts as deleted) |

Only changes of the title, times or time zone are sent. Each event carries the task's time zone and a 30-minute pop-up reminder. The access token comes from `OAuth2AuthorizedClientManager`, which refreshes an expired token and stores the new one.

Users without a stored Google token are skipped. A failed call is repeated after 1, 2, 4... minutes, 10 attempts in all; after that the task is sent again when it is next edited. See [Reliable calendar sync](README.md#reliable-calendar-sync).

## Data model

See [er.puml](er.puml) and the *Database Schema* section of [BACKEND_DOCUMENTATION.md](BACKEND_DOCUMENTATION.md).

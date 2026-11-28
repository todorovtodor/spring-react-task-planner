# Authentication Guide

## Overview

- **Server-side sessions.** After a successful login the server keeps the `SecurityContext` in the HTTP session and sends a `JSESSIONID` cookie (HttpOnly, SameSite=Lax; set `secure=true` behind HTTPS).
- Two ways to log in: **e-mail + password** (BCrypt) or **Google** (OAuth2 Authorization Code + OIDC).
- Roles: `USER` (default) and `ADMIN` (defined, not used yet).
- The frontend keeps **no user data of its own**. It calls `GET /api/auth/me` to learn who is logged in; the cookie is the only credential.

## Local login

1. `POST /api/auth/register` creates the user (BCrypt hash, role `USER`).
2. `POST /api/auth/login` with `{email, password}`:
   - looks the user up by e-mail and authenticates `username + password` through the `AuthenticationManager`;
   - rotates the session id (session-fixation protection) and stores the authenticated context in the session;
   - wrong password and unknown e-mail give the same `401 "Invalid email or password"`.
3. Later requests carry the cookie. `GET /api/auth/me` returns the current user.
4. `POST /api/auth/logout` invalidates the session and deletes the cookie.

## Google login (OAuth2 / OIDC)

1. The SPA sends the browser to `/oauth2/authorization/google`.
2. Google asks for consent (scopes `openid profile email` and Calendar), then redirects to `/login/oauth2/code/google`.
3. `CustomOidcUserService` creates or links the local user (matched by e-mail, otherwise by Google `sub`), stores the access token and expiry, and exposes the **local username** as the principal name.
4. Spring establishes the same kind of session and redirects the browser to `APP_FRONTEND_URL`; nothing about the user is placed in the URL.
5. The SPA calls `/api/auth/me`.

Failure redirects to `/login?error=oauth2_failed`.

## Who is the caller?

Controllers receive `java.security.Principal`; `principal.getName()` is the username for both login types, and `UserService.getByUsername` loads the user. A session whose user no longer exists is answered with `401`. The API never reads a user id from the request.

## Route rules

| Route | Access |
|-------|--------|
| `POST /api/auth/login`, `POST /api/auth/register` | public |
| `/oauth2/**`, `/login/**` (OAuth handshake) | public |
| everything else under `/api/**`, Swagger UI | authenticated |
| any other path | denied |

## Token handling (Google Calendar)

- The access token and its expiry are saved on the user at login; during the session Spring also holds an `OAuth2AuthorizedClient`.
- Calendar calls use the authorized client first, then the stored token, and refresh on `401` when a refresh token is available. See [API_DOCUMENTATION.md](API_DOCUMENTATION.md#google-calendar-sync).

## Security notes

- Passwords: BCrypt, never logged or returned. Accounts created through Google have no password.
- CSRF protection is off by design: SameSite=Lax cookie and JSON-only mutating endpoints. Turn it on if you add form posts or `SameSite=None`.
- CORS allows only `APP_FRONTEND_URL`, with credentials.
- Secrets come from environment variables ([.env.example](.env.example)); never commit them.
- Known gaps: no login rate limiting, local e-mails are not verified before an existing account is linked to a Google login, provider tokens are stored unencrypted.

## Adding another OAuth provider

1. Add `spring.security.oauth2.client.registration.<id>.*` (and `provider.<id>.*` if needed) to `application.properties`.
2. Extend `OAuth2UserService#processOAuth2User` to map the provider's attributes (Facebook is already stubbed there).
3. Register the redirect URI `/login/oauth2/code/<id>` with the provider.
4. Add a button linking to `/oauth2/authorization/<id>`.

# Authentication Guide

## Overview

- **Server-side sessions.** After a successful login the server keeps the `SecurityContext` in the HTTP session and sends a `JSESSIONID` cookie (HttpOnly, SameSite=Lax; set `secure=true` behind HTTPS).
- Two ways to log in: **e-mail + password** (BCrypt) or **Google** (OAuth2 Authorization Code + OIDC).
- Roles: `USER` (default) and `ADMIN` (defined, not used yet).
- The frontend keeps **no user data of its own**. It calls `GET /api/auth/me` to learn who is logged in; the cookie is the only credential.

## Local login

1. `POST /api/auth/register` creates the user (BCrypt hash, role `USER`).
2. `POST /api/auth/login` with `{email, password}`:
   - looks the user up by e-mail (ignoring case) and authenticates `username + password` through the `AuthenticationManager`;
   - rotates the session id (session-fixation protection) and stores the authenticated context in the session;
   - wrong password and unknown e-mail give the same `401 "Invalid email or password"`.
3. Later requests carry the cookie. `GET /api/auth/me` returns the current user.
4. `POST /api/auth/logout` invalidates the session and deletes the cookie.

## Google login (OAuth2 / OIDC)

1. The SPA sends the browser to `/oauth2/authorization/google`.
2. Google asks for consent (scopes `openid profile email` and Calendar, `access_type=offline`, `prompt=consent`), then redirects to `/login/oauth2/code/google`.
3. `CustomOidcUserService` finds or creates the local user and exposes the **local username** as the principal name.
4. Spring establishes the same kind of session, stores the tokens and redirects the browser to `APP_FRONTEND_URL`; nothing about the user is placed in the URL.
5. The SPA calls `/api/auth/me`.

Failure redirects to `/login?error=account_exists` or `/login?error=oauth2_failed`.

The client id and secret are optional at start-up; only Google login needs them.

## Account linking

The Google `sub` is the identity; `OAuth2UserService` applies these rules in order:

1. A user already has this `sub`: that user is logged in, even if their e-mail has changed.
2. The request comes from a logged-in user without a Google identity: Google is connected to that user. The profile page offers this as **Connect Google Calendar**.
3. The e-mail (ignoring case) belongs to an existing account: the login is refused with `account_exists`.
4. Otherwise a new account without a password is created. The username is the part before `@`, with a numeric suffix if taken.

An e-mail alone never opens an existing account, because local e-mails are not verified: somebody could register another person's address and wait for them to arrive through Google (account pre-hijacking).

`/api/auth/me` and the other user responses report `googleConnected`. Connecting Google does not change `authProvider`, so the password keeps working.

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

- Spring Security's `JdbcOAuth2AuthorizedClientService` stores the access and refresh token in the `oauth2_authorized_client` table, so calendar sync survives a restart and also works after a password login.
- `OAuth2AuthorizedClientManager` (`config/OAuth2ClientConfig`) refreshes an expired access token before it is used.
- The rows follow a username change and are removed with the user. See [API_DOCUMENTATION.md](API_DOCUMENTATION.md#google-calendar-sync).

## Security notes

- Passwords: BCrypt, never logged or returned. Accounts created through Google have no password.
- CSRF protection is off by design: SameSite=Lax cookie and JSON-only mutating endpoints. Turn it on if you add form posts or `SameSite=None`.
- CORS allows only `APP_FRONTEND_URL`, with credentials.
- Secrets come from environment variables ([.env.example](.env.example)); never commit them.
- Known gaps: no login rate limiting, local e-mails are not verified, Google tokens are stored unencrypted.

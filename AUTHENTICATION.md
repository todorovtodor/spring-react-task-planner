# Authentication Guide

## Overview
- Uses Spring Security (session-based) with local login (email/password) and Google OAuth2 (Authorization Code + OIDC).
- Roles: `USER` (default), `ADMIN` (reserved). Session is tracked via `JSESSIONID` cookie (SameSite=Lax, Secure=false in dev).
- Passwords are BCrypt-hashed. OAuth users may have null `password`.

## Local Login (Email/Password)
1. **Register** (`POST /api/auth/register`): creates user with BCrypt password; role USER.
2. **Login** (`POST /api/auth/login`): authenticates via `AuthenticationManager`; on success, Spring Security sets `JSESSIONID` cookie.
3. **Session**: subsequent requests include cookie automatically; backend checks authentication for protected endpoints.
4. **Current user**: `GET /api/auth/me` reads `SecurityContext` and returns the authenticated user.

### Key Classes
- `SecurityConfig`: configures form login endpoints, CORS, CSRF disabled for APIs, public vs protected routes.
- `MyUserDetailsService`: loads user by username/email for Spring Security.
- `AuthApiController`: register, login, profile endpoints.
- `UserService`: user CRUD and password hashing.

## OAuth2 / OIDC (Google)
1. Frontend hits `/oauth2/authorization/google` → redirects to Google consent.
2. Google redirects back to `/login/oauth2/code/google` with auth code.
3. Spring exchanges code for tokens; `CustomOidcUserService`/`CustomOAuth2UserService` process attributes via `OAuth2UserService#processOAuth2User`.
4. User is created/updated (email as key), `auth_provider=GOOGLE`, `provider_id`, tokens stored (`provider_access_token`, `provider_refresh_token`, `provider_token_expiry`).
5. Authorities mapped from `roles` to `ROLE_*`; session established with `JSESSIONID`.

### Token Handling
- Tokens saved on login; access token also kept in `OAuth2AuthorizedClientService` (in-memory by default).
- Calendar sync uses `OAuth2AuthorizedClient` first, then stored `provider_access_token`; refreshes with `refresh_token` on 401.

## Public vs Protected Routes
- **Public**: `/api/auth/register`, `/api/auth/login`, `/login/oauth2/**`, `/oauth2/**`, `/test-mail`, static assets.
- **Protected**: `/api/tasks/**`, `/api/auth/me`, `/api/auth/profile`, `/api/oauth2/**` (after login).

## Session & Cookies
- Cookie: `JSESSIONID`, SameSite=Lax, Secure=false (dev), HttpOnly=true.
- To log out: `POST /logout` (Spring Security) or clear session.

## Data Model
- `users`: stores credentials, provider data, theme, createdDate.
- `user_roles`: role set per user.
- `tasks`: linked by `user_id` (authorization enforces ownership in services/controllers).

## Security Notes
- BCrypt for passwords; never store plaintext.
- CSRF disabled for API; enable if serving forms from same origin.
- CORS allows localhost:5173 (React dev). Adjust for production origin.
- Avoid committing real secrets; override via environment variables.

## Adding Another OAuth Provider (outline)
1. Add provider config under `spring.security.oauth2.client.registration/ provider.*` in `application.properties`.
2. Extend `OAuth2UserService#processOAuth2User` to map attributes for the new provider.
3. Update allowed redirect URIs with the provider.
4. Optionally add UI button pointing to `/oauth2/authorization/{provider}`.

# Facebook OAuth2 Integration - Architecture & Flow Diagrams

## System Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────┐
│                         Todo App Application                         │
├─────────────────────────────────────────────────────────────────────┤
│                                                                       │
│  ┌──────────────────┐          ┌─────────────────────────────────┐ │
│  │  Login Template  │          │   Spring Security Config         │ │
│  │   (login.html)   │          │  - Form Login enabled            │ │
│  │                  │          │  - OAuth2 Login enabled          │ │
│  │ [Traditional]    │          │  - CSRF protection enabled       │ │
│  │ [Facebook Login] │          │  - Custom OAuth2 Service         │ │
│  └────────┬─────────┘          └────────────────┬──────────────┘ │
│           │                                      │                 │
│           └──────────────┬───────────────────────┘                 │
│                          │                                          │
│                          ▼                                          │
│        ┌────────────────────────────────────────┐                 │
│        │   Authentication Filter Chain          │                 │
│        │  (Spring Security Processing)          │                 │
│        └────────────┬──────────────┬─────────────┘                 │
│                     │              │                               │
│         ┌───────────┘              └──────────────┐               │
│         │                                         │                │
│         ▼                                         ▼                │
│    ┌─────────────────┐                  ┌──────────────────────┐ │
│    │  Form Login     │                  │  OAuth2 Login        │ │
│    │  Processing     │                  │  Processing          │ │
│    │                 │                  │                      │ │
│    │ Uses:           │                  │ Uses:                │ │
│    │ - UserService   │                  │ - CustomOAuth2       │ │
│    │ - Password      │                  │   UserService        │ │
│    │   Encoder       │                  │ - OAuth2UserService  │ │
│    └────────┬────────┘                  └──────────┬───────────┘ │
│             │                                       │               │
│             └──────────────┬────────────────────────┘               │
│                            │                                        │
│                            ▼                                        │
│        ┌─────────────────────────────────────┐                    │
│        │   User Repository & Database        │                    │
│        │  - Find by username                 │                    │
│        │  - Find by email                    │                    │
│        │  - Find by auth provider + ID       │                    │
│        │  - Create/Update user records       │                    │
│        └────────────────┬────────────────────┘                    │
│                         │                                          │
│                         ▼                                          │
│            ┌──────────────────────────┐                           │
│            │   PostgreSQL Database    │                           │
│            │   (users table)          │                           │
│            │                          │                           │
│            │ Fields:                  │                           │
│            │ - id (PK)                │                           │
│            │ - username               │                           │
│            │ - password (nullable)    │                           │
│            │ - email                  │                           │
│            │ - auth_provider (NEW)    │                           │
│            │ - provider_id (NEW)      │                           │
│            │ - roles                  │                           │
│            │ - theme                  │                           │
│            └──────────────────────────┘                           │
│                                                                     │
└─────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────────┐
│                     External: Facebook API                           │
├─────────────────────────────────────────────────────────────────────┤
│                                                                       │
│  ┌──────────────────────┐  ┌──────────────────┐  ┌──────────────┐ │
│  │ Authorization        │  │ Token Exchange   │  │ User Info    │ │
│  │ Endpoint             │  │ Endpoint         │  │ Endpoint     │ │
│  │ /v18.0/dialog/oauth  │  │ /oauth/access_   │  │ /me          │ │
│  │                      │  │ token            │  │              │ │
│  └──────────────────────┘  └──────────────────┘  └──────────────┘ │
│                                                                       │
└─────────────────────────────────────────────────────────────────────┘
```

## OAuth2 Login Flow Sequence Diagram

```
User          Browser           Todo App        Spring OAuth2      Facebook API
 │              │                 │                  │                  │
 ├──────────────────────────────────────────────────────────────────────┤
 │                  1. User clicks "Login with Facebook"                 │
 │                                                                       │
 ├──────────────────────┐                                               │
 │                      │                                               │
 │                      ▼                                               │
 │                 GET /oauth2/authorization/facebook                   │
 │                      │                                               │
 │                      ├──────────────────────────────────────────────▶│
 │                      │         Redirect to Facebook                  │
 │                      │                                               │
 │                      │  302 Found                                    │
 │                      │  Location: facebook.com/dialog/oauth...      │
 │◀─────────────────────┼───────────────────────────────────────────────┤
 │                      │                                               │
 │ 2. User grants      │                                               │
 │    permissions on   │                                               │
 │    Facebook         │                                               │
 │                      │                                               │
 │ 3. Redirected back  │                                               │
 │    with auth code   │                                               │
 │                      │                                               │
 ├──────────────────────┐                                               │
 │                      │                                               │
 │                      ▼                                               │
 │      GET /login/oauth2/code/facebook?code=ABC123&state=XYZ          │
 │                      │                                               │
 │                      ├────────────────────────────────────────▶      │
 │                      │                                               │
 │                      │ 4. Exchange code for access token             │
 │                      │                                               │
 │                      ├──────────────────────────────────────────────▶│
 │                      │    POST /oauth/access_token                   │
 │                      │    ?client_id=...&client_secret=...           │
 │                      │                                               │
 │                      │                  5. Return access token       │
 │                      │◀──────────────────────────────────────────────┤
 │                      │                                               │
 │                      │ 6. Request user info with access token        │
 │                      │                                               │
 │                      ├──────────────────────────────────────────────▶│
 │                      │    GET /me?fields=id,email,name,picture       │
 │                      │    Authorization: Bearer {access_token}       │
 │                      │                                               │
 │                      │                  7. Return user attributes    │
 │                      │◀──────────────────────────────────────────────┤
 │                      │                                               │
 │                      │ 8. CustomOAuth2UserService.loadUser()         │
 │                      │    Process OAuth2 user                        │
 │                      │                                               │
 │                      │ 9. OAuth2UserService.processOAuth2User()      │
 │                      │    - Extract email, name, provider ID         │
 │                      │    - Create or find existing user             │
 │                      │    - Set auth provider to FACEBOOK            │
 │                      │    - Save to database                         │
 │                      │                                               │
 │                      │ 10. Convert roles to authorities              │
 │                      │                                               │
 │                      │ 11. Return authenticated OAuth2User           │
 │                      │                                               │
 │                      │ 12. Create session with authorities           │
 │                      │                                               │
 │                      ▼                                               │
 │                  302 Found                                           │
 │                  Location: /                                        │
 │◀─────────────────────────────────────────────────────────────────────┤
 │                      │                                               │
 │ 13. Redirected to   │                                               │
 │     home page ("/") │                                               │
 │                      │                                               │
 │ 14. Logged in!      │                                               │
 │                      │                                               │
```

## User Processing Decision Tree

```
                    User logs in with Facebook
                              │
                              ▼
                   CustomOAuth2UserService
                   loads user from Facebook
                              │
                              ▼
              OAuth2UserService.processOAuth2User()
                              │
                    ┌─────────┴─────────┐
                    │                   │
                    ▼                   ▼
         Extract Facebook User    Check Database
         - Email                  Status
         - Name
         - Provider ID            ┌─────────┬─────────┐
                                  │         │         │
                                  ▼         ▼         ▼
                            Exists by   Exists by   New
                            Email       Provider ID  User
                               │           │         │
                               ▼           ▼         ▼
                         Update OAuth  Update OAuth Create User
                         Fields        Fields      with OAuth
                         Return User   Return User Return User
                               │           │         │
                               └─────────┬─────────┘
                                         │
                                         ▼
                              Set Role (USER)
                              Set Theme (LIGHT)
                              Set Password (NULL)
                                         │
                                         ▼
                           Return Configured User
                                         │
                                         ▼
                          Create Spring Security
                          Authentication with
                          Proper Authorities
                                         │
                                         ▼
                                   User Logged In
```

## Component Interactions Diagram

```
┌─────────────────────────────────────────────────────────────────┐
│                     Spring Security Flow                         │
│                                                                   │
│  HttpSecurity Config                                             │
│  ├─ Form Login Endpoint:  /login (POST)                         │
│  ├─ OAuth2 Endpoints:     /oauth2/authorization/**              │
│  │                        /login/oauth2/code/**                │
│  │                                                               │
│  └─ Security Filters                                             │
│     ├─ UsernamePasswordAuthenticationFilter                     │
│     ├─ OAuth2LoginAuthenticationFilter                          │
│     └─ ... other filters ...                                    │
│                                                                   │
└──────────────────────────┬──────────────────────────────────────┘
                           │
           ┌───────────────┴───────────────┐
           │                               │
           ▼                               ▼
    ┌─────────────────────┐        ┌──────────────────────┐
    │ Form Login Path     │        │ OAuth2 Login Path    │
    │                     │        │                      │
    │ 1. POST /login      │        │ 1. Click Facebook    │
    │ 2. Extract creds    │        │ 2. /oauth2/authz/fb  │
    │ 3. Load user from   │        │ 3. CustomOAuth2      │
    │    UserDetailsServ  │        │    UserService.load  │
    │ 4. Verify password  │        │ 4. Process OAuth2    │
    │ 5. Create auth      │        │    User (create/find)│
    │ 6. Set session      │        │ 5. Convert roles     │
    │ 7. Redirect /       │        │ 6. Create auth       │
    │                     │        │ 7. Redirect /        │
    │ Uses:               │        │                      │
    │ - PasswordEncoder   │        │ Uses:                │
    │ - UserDetailsServ   │        │ - CustomOAuth2       │
    │                     │        │ - OAuth2UserService  │
    │                     │        │ - UserRepository     │
    └────────┬────────────┘        └──────────┬───────────┘
             │                                 │
             └────────────────┬────────────────┘
                              │
                              ▼
                    ┌──────────────────────┐
                    │  User Repository     │
                    │                      │
                    │  Queries:            │
                    │  - findByUsername()  │
                    │  - findByEmail()     │
                    │  - findByAuthProv... │
                    │  - save(user)        │
                    └────────────┬─────────┘
                                 │
                                 ▼
                         PostgreSQL DB
                         (users table)
```

## Database Schema Update

```
Before Integration:
┌──────────────────────────────────────┐
│           users (table)               │
├──────────────────────────────────────┤
│ id (PK)                              │
│ username (UNIQUE, NOT NULL)          │
│ password (NOT NULL)         ← Issue  │
│ email (NOT NULL)                     │
│ theme (ENUM)                         │
│ roles (Collection via JT)            │
└──────────────────────────────────────┘


After Integration:
┌──────────────────────────────────────┐
│           users (table)               │
├──────────────────────────────────────┤
│ id (PK)                              │
│ username (UNIQUE, NOT NULL)          │
│ password (NULLABLE)         ← NEW!   │
│ email (NOT NULL)                     │
│ theme (ENUM)                         │
│ auth_provider (ENUM, NOT NULL) ← NEW!│
│ provider_id (VARCHAR, NULLABLE) ← NEW│
│ roles (Collection via JT)            │
└──────────────────────────────────────┘

┌──────────────────────────────────────┐
│      Index (for performance)         │
├──────────────────────────────────────┤
│ idx_auth_provider_provider_id        │
│ (auth_provider, provider_id)         │
└──────────────────────────────────────┘
```

---

These diagrams show the complete architecture and flow of the Facebook OAuth2 integration.

# Google OAuth2 Integration - Quick Start

## What Was Added

This implementation adds Google login support to your Todo App using Spring Security OAuth2.

## Configuration Steps

### 1. Get Google App Credentials
- Visit https://console.cloud.google.com/
- Create a new project
- Enable Google+ API
- Create OAuth 2.0 credentials (Web application)
- Get your **Client ID** and **Client Secret**
- Add OAuth redirect URI: `http://localhost:8080/login/oauth2/code/google` (for local) or your production domain

### 2. Update application.properties
Open `src/main/resources/application.properties` and update:
```properties
spring.security.oauth2.client.registration.google.client-id=YOUR_CLIENT_ID
spring.security.oauth2.client.registration.google.client-secret=YOUR_CLIENT_SECRET
```

### 3. Run Database Migration
The database will be automatically migrated on startup with:
- New `auth_provider` column (tracks LOCAL, FACEBOOK, GOOGLE)
- New `provider_id` column (stores Google user ID)
- Password becomes optional for OAuth2 users

### 4. Test It Out
1. Start your application
2. Navigate to `/login`
3. Click "Login with Google" button
4. Grant permissions when prompted
5. You'll be automatically logged in

## Key Components

| File | Purpose |
|------|---------|
| [OAuth2UserService.java](src/main/java/com/example/todoapp/service/OAuth2UserService.java) | Processes OAuth2 authentication and creates/updates users |
| [CustomOAuth2UserService.java](src/main/java/com/example/todoapp/config/CustomOAuth2UserService.java) | Spring's OAuth2 service integration layer |
| [SecurityConfig.java](src/main/java/com/example/todoapp/config/SecurityConfig.java) | Security configuration with OAuth2 login |
| [User.java](src/main/java/com/example/todoapp/model/User.java) | Updated with OAuth2 fields |
| [login.html](src/main/resources/templates/login.html) | UI with Google login button |
| [pom.xml](pom.xml) | Added `spring-boot-starter-oauth2-client` dependency |

## How It Works

```
User clicks "Login with Google"
           ↓
    Redirected to Google
           ↓
    User grants permissions
           ↓
    Redirected back with auth code
           ↓
    CustomOAuth2UserService processes response
           ↓
    OAuth2UserService creates/updates user in DB
           ↓
    User logged in automatically
           ↓
    Redirected to home page
```

## Database Changes

```sql
-- New columns added to users table
auth_provider VARCHAR(50) DEFAULT 'LOCAL' NOT NULL
provider_id VARCHAR(255)
password made NULLABLE
```

## User Creation Rules

When a user logs in with Google:
1. Check if user exists by email → use existing account
2. Check if user exists by provider ID → use existing account
3. Create new user with:
   - Email from Google
   - Username: `email_prefix_google` (e.g., `john_google`)
   - Auth Provider: `GOOGLE`
   - Provider ID: Google's user ID (sub claim)

## Production Checklist

- [ ] Get production Client ID and Secret from Google Cloud
- [ ] Update OAuth redirect URI to production domain
- [ ] Use environment variables instead of hardcoding credentials
- [ ] Enable HTTPS (required by Google)
- [ ] Test the complete login flow
- [ ] Monitor for any authentication errors in logs

## Troubleshooting

**Can't see Google login button?**
- Verify Font Awesome is loading (check browser console)
- Make sure you're on the login page (`/login`)

**"Invalid OAuth redirect URI" error?**
- Check Google Cloud Console → APIs & Services → Credentials
- Ensure redirect URI exactly matches your configured URI
- Account for http vs https

**User not created after login?**
- Check database migration ran (`V3__oauth2_facebook_support.sql`)
- Verify email was provided by Google
- Check application logs for detailed errors

## Next Steps

1. **Set up additional OAuth providers** - Facebook, GitHub, LinkedIn available
2. **Account Linking** - Allow users to connect multiple OAuth providers
3. **Profile Sync** - Pull profile picture and other data from Google

---

For detailed setup instructions, see [GOOGLE_OAUTH2_SETUP.md](GOOGLE_OAUTH2_SETUP.md)

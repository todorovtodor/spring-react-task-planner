# Google OAuth2 Integration - Configuration Checklist

## Pre-Integration Setup (Before Running Application)

### Step 1: Create Google Cloud Account
- [ ] Go to https://console.cloud.google.com/
- [ ] Sign in or create a new Google account
- [ ] Verify your email

### Step 2: Create a Google Cloud Project
- [ ] Click "Create Project"
- [ ] Enter project name
- [ ] Click "Create"
- [ ] Wait for it to finish

### Step 3: Enable Google+ API
- [ ] Left menu → APIs & Services → Library
- [ ] Search "Google+ API"
- [ ] Click it → Enable

### Step 4: Create OAuth2 Credentials
- [ ] Left menu → APIs & Services → Credentials
- [ ] Click "Create Credentials" → OAuth 2.0 Client ID
- [ ] Choose "Web application"
- [ ] Under "Authorized redirect URIs" add: `http://localhost:8080/login/oauth2/code/google`
- [ ] Click Create
- [ ] Copy **Client ID** and **Client Secret**

### Step 5: Configure OAuth Redirect URIs
- [ ] In Google Cloud Console → Credentials → OAuth 2.0 Client ID settings
- [ ] Add for **local development**: `http://localhost:8080/login/oauth2/code/google`
- [ ] Add for **production**: `https://yourdomain.com/login/oauth2/code/google`
- [ ] Save changes

### Step 6: Update application.properties
- [ ] Open `src/main/resources/application.properties`
- [ ] Find these lines:
  ```properties
  spring.security.oauth2.client.registration.google.client-id=YOUR_GOOGLE_CLIENT_ID
  spring.security.oauth2.client.registration.google.client-secret=YOUR_GOOGLE_CLIENT_SECRET
  ```
- [ ] Replace:
  - [ ] `YOUR_GOOGLE_CLIENT_ID` with your Client ID
  - [ ] `YOUR_GOOGLE_CLIENT_SECRET` with your Client Secret
- [ ] Save file

### Step 7: Build and Run Application
- [ ] Run: `mvn clean install`
- [ ] Wait for build to complete successfully
- [ ] Verify no compilation errors
- [ ] Run: `mvn spring-boot:run`
- [ ] Wait for "Started TodoappApplication" message

### Step 8: Test the Application
- [ ] Open browser to `http://localhost:8080/login`
- [ ] Verify you see:
  - [ ] Username/Password login form
  - [ ] "Login with Facebook" button with Facebook icon
  - [ ] "Register here" link

### Step 9: Test Facebook Login Flow
- [ ] Click "Login with Facebook" button
- [ ] You should be redirected to Facebook login
- [ ] Log in with your Facebook account
- [ ] When asked for permissions, click "Continue"
- [ ] You should be redirected back to your app
- [ ] You should see the home page (logged in)

### Step 10: Verify Database Changes
- [ ] Connect to PostgreSQL database
- [ ] Run: `SELECT * FROM users;`
- [ ] Verify your user record shows:
  - [ ] `auth_provider` = `FACEBOOK`
  - [ ] `provider_id` = your Facebook user ID
  - [ ] `password` = NULL (for OAuth2 user)

## Production Deployment Checklist

### Before Going Live
- [ ] Obtained production Facebook App ID and Secret
- [ ] Updated application.properties (or use environment variables)
- [ ] Changed OAuth redirect URI to production domain
- [ ] Enabled HTTPS for your application
- [ ] Tested complete login flow in production environment
- [ ] Set up monitoring/logging for authentication issues
- [ ] Created backup of database
- [ ] Documented emergency rollback procedure

### Environment Variables (Recommended)
Instead of hardcoding credentials, use environment variables:

```bash
# Linux/Mac
export FACEBOOK_APP_ID=your_app_id
export FACEBOOK_APP_SECRET=your_app_secret

# Windows PowerShell
$env:FACEBOOK_APP_ID="your_app_id"
$env:FACEBOOK_APP_SECRET="your_app_secret"

# Windows Command Prompt
set FACEBOOK_APP_ID=your_app_id
set FACEBOOK_APP_SECRET=your_app_secret
```

Then update application.properties:
```properties
spring.security.oauth2.client.registration.facebook.client-id=${FACEBOOK_APP_ID}
spring.security.oauth2.client.registration.facebook.client-secret=${FACEBOOK_APP_SECRET}
```

## Troubleshooting

### Issue: "Invalid OAuth redirect URI"
- [ ] Check Facebook App Settings → Facebook Login → Settings
- [ ] Verify exact match (including protocol: http vs https)
- [ ] No trailing slashes
- [ ] Wait a few minutes (changes take time to propagate)

### Issue: "Application error" when clicking Facebook button
- [ ] Check application logs for detailed error
- [ ] Verify App ID and Secret are correct
- [ ] Verify client-id and client-secret in application.properties
- [ ] Check browser console for JavaScript errors

### Issue: "Email not available"
- [ ] User may have restricted email in Facebook privacy settings
- [ ] Currently requesting: `email,public_profile`
- [ ] User needs to grant email permission in Facebook privacy settings

### Issue: User not created in database
- [ ] Run database migration: `mvn flyway:info`
- [ ] Check `users` table has `auth_provider` column
- [ ] Check `users` table has `provider_id` column
- [ ] Verify password column is nullable

### Issue: Can't see Facebook button on login page
- [ ] Hard refresh browser (Ctrl+F5)
- [ ] Check Font Awesome CDN is accessible
- [ ] Verify login.html was updated correctly
- [ ] Check browser console for CSS loading errors

## Quick Verification Commands

### Check if migration ran
```sql
SELECT column_name, is_nullable FROM information_schema.columns 
WHERE table_name = 'users' 
ORDER BY ordinal_position;
```

### Check logged-in user
```sql
SELECT id, username, email, auth_provider, provider_id 
FROM users 
ORDER BY id DESC 
LIMIT 1;
```

### View application logs
```bash
mvn spring-boot:run | grep -i "oauth\|facebook\|authentication"
```

## File Verification Checklist

- [ ] `pom.xml` contains `spring-boot-starter-oauth2-client`
- [ ] `application.properties` has Facebook OAuth2 config
- [ ] `User.java` has `authProvider` and `providerId` fields
- [ ] `UserRepository.java` has `findByAuthProviderAndProviderId()` method
- [ ] `SecurityConfig.java` has OAuth2 login configuration
- [ ] `OAuth2UserService.java` exists and handles user creation
- [ ] `CustomOAuth2UserService.java` exists and extends DefaultOAuth2UserService
- [ ] `login.html` shows "Login with Facebook" button
- [ ] `V3__oauth2_facebook_support.sql` migration file exists

## Support Resources

- [Spring Security OAuth2 Docs](https://spring.io/projects/spring-security)
- [Facebook Login Docs](https://developers.facebook.com/docs/facebook-login)
- [OAuth 2.0 Specification](https://tools.ietf.org/html/rfc6749)
- Application logs (check for detailed error messages)

---

**Status**: Ready for configuration and testing

Once you complete the checklist above, your Facebook OAuth2 integration will be fully functional!

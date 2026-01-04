# Google OAuth2 Integration Setup Guide

## Overview
This guide explains how to set up Google login integration for your Todo App application.

## Prerequisites
- A Google Account
- Access to [Google Cloud Console](https://console.cloud.google.com/)
- Your application running on a specific domain/localhost

## Step 1: Create a Google Cloud Project

1. Go to [Google Cloud Console](https://console.cloud.google.com/)
2. Click "Select a Project" → "New Project"
3. Enter your project name
4. Click "Create"
5. Wait for the project to be created

## Step 2: Enable Google+ API

1. In the Cloud Console, go to "APIs & Services" → "Library"
2. Search for "Google+ API"
3. Click on "Google+ API"
4. Click the "Enable" button
5. Wait for it to enable

## Step 3: Configure OAuth Redirect URIs

1. Go to "APIs & Services" → "Credentials"
2. Click "Create Credentials" → "OAuth 2.0 Client ID"
3. Choose "Web application" as the application type
4. Under "Authorized redirect URIs", add:
   - For local development: `http://localhost:8080/login/oauth2/code/google`
   - For production: `https://yourdomain.com/login/oauth2/code/google`
5. Click "Create"

## Step 4: Get Your Credentials

1. In the OAuth 2.0 Client IDs section, click on your web app credentials
2. Copy your **Client ID** and **Client Secret** - you'll need these

## Step 5: Update application.properties

Replace the placeholders in `src/main/resources/application.properties`:

```properties
spring.security.oauth2.client.registration.google.client-id=YOUR_CLIENT_ID
spring.security.oauth2.client.registration.google.client-secret=YOUR_CLIENT_SECRET
```

### Environment Variables (Recommended for Production)

Instead of hardcoding credentials, use environment variables:

```properties
spring.security.oauth2.client.registration.google.client-id=${GOOGLE_CLIENT_ID}
spring.security.oauth2.client.registration.google.client-secret=${GOOGLE_CLIENT_SECRET}
```

Then set these environment variables in your deployment:
```bash
export GOOGLE_CLIENT_ID=your_client_id
export GOOGLE_CLIENT_SECRET=your_client_secret
```

## Step 6: Database Migration

The migration file `V3__oauth2_facebook_support.sql` will automatically:
- Add `auth_provider` column to track authentication provider
- Add `provider_id` column to store Google user ID
- Make password nullable for OAuth2 users
- Create indexes for efficient lookups

## Key Features Implemented

### 1. User Model Updates
- Added `authProvider` field to track authentication method (LOCAL, GOOGLE)
- Added `providerId` field to store OAuth2 provider's user ID
- Made password nullable for OAuth2-authenticated users

### 2. OAuth2 User Service (`OAuth2UserService.java`)
- Handles user creation/update from OAuth2 provider data
- Extracts email, name, and provider ID
- Automatically creates new users from Google data
- Links existing users by email

### 3. Custom OAuth2 User Service (`CustomOAuth2UserService.java`)
- Extends Spring's `DefaultOAuth2UserService`
- Processes OAuth2 authentication
- Converts user roles to Spring Security authorities
- Ensures proper user record creation in database

### 4. Security Configuration Updates
- Added `.oauth2Login()` configuration to SecurityConfig
- Integrated custom OAuth2 user service
- Configured redirect URI handling
- Maintained existing form login functionality

### 5. Login UI Enhancement
- Added "Login with Google" button on login page
- Used Google's brand colors (#4285F4)
- Added Font Awesome icons for visual appeal
- Responsive design using Bootstrap

## User Registration Flow

### Facebook Login Flow:
1. User clicks "Login with Facebook"
2. Redirected to Facebook authorization page
3. User grants permissions (email, public profile)
4. User redirected back to your app with authorization code
5. Backend exchanges code for access token
6. Backend retrieves user info from Facebook
7. Database is checked/updated with user data:
   - If user exists by email: updates OAuth2 fields
   - If user exists by provider ID: uses existing record
   - If new user: creates new account with username derived from email
8. User is logged in automatically
9. Redirected to home page

## Security Considerations

1. **Sensitive Data**: Never commit `application.properties` with real credentials to version control
2. **HTTPS Only**: Facebook OAuth2 only works over HTTPS in production
3. **Secure Storage**: Use environment variables or secure config servers for credentials
4. **Scope Minimization**: Currently requesting `email,public_profile` - only add scopes you need
5. **CSRF Protection**: Spring Security automatically handles CSRF tokens

## Testing Locally

1. Set your application URL in Facebook App settings to `http://localhost:8080`
2. Add valid OAuth redirect URI: `http://localhost:8080/login/oauth2/code/facebook`
3. Update application.properties with your test App ID and Secret
4. Run the application and test the login flow

## Troubleshooting

### Issue: "Invalid OAuth redirect URI"
- **Solution**: Ensure the redirect URI in Facebook settings exactly matches your configured URI
- Check for trailing slashes and protocol (http vs https)

### Issue: "Email not available from facebook"
- **Solution**: User has restricted email visibility in Facebook settings
- Request additional scopes if available

### Issue: "User creation fails"
- **Solution**: Check database migration ran successfully
- Verify `auth_provider` and `provider_id` columns exist

### Issue: "Can't connect to Facebook"
- **Solution**: Verify App ID and Secret are correct
- Check network connectivity
- Verify OAuth redirect URI is correctly configured

## Future Enhancements

Consider implementing:
- Google OAuth2 login (GOOGLE provider already defined)
- GitHub OAuth2 login
- Microsoft OAuth2 login
- Account linking (connect multiple OAuth providers to one account)
- Social profile data sync (profile picture, etc.)

## File Changes Summary

1. **pom.xml**: Added `spring-boot-starter-oauth2-client` dependency
2. **application.properties**: Added Facebook OAuth2 configuration
3. **User.java**: Added OAuth2-related fields
4. **UserRepository.java**: Added OAuth2 query method
5. **SecurityConfig.java**: Added OAuth2 login configuration
6. **OAuth2UserService.java**: New service to process OAuth2 users
7. **CustomOAuth2UserService.java**: New custom OAuth2 user service
8. **login.html**: Added Facebook login button
9. **V3__oauth2_facebook_support.sql**: Database migration

## References

- [Spring Security OAuth2 Documentation](https://spring.io/projects/spring-security)
- [Facebook Login Documentation](https://developers.facebook.com/docs/facebook-login)
- [OAuth 2.0 Specification](https://tools.ietf.org/html/rfc6749)

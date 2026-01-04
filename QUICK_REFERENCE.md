# 🎯 Google OAuth2 Integration - Quick Reference Card

## ⚡ 30-Second Setup

```bash
# 1. Get Google Client ID & Secret from console.cloud.google.com

# 2. Update application.properties
spring.security.oauth2.client.registration.google.client-id=YOUR_CLIENT_ID
spring.security.oauth2.client.registration.google.client-secret=YOUR_CLIENT_SECRET

# 3. Build and run
mvn clean install && mvn spring-boot:run

# 4. Test at http://localhost:8080/login
```

---

## 📋 Configuration Checklist

- [ ] Created Google Cloud Project at console.cloud.google.com
- [ ] Enabled Google+ API
- [ ] Created OAuth 2.0 credentials (Web application)
- [ ] Got Client ID and Client Secret
- [ ] Added `http://localhost:8080/login/oauth2/code/google` to Authorized redirect URIs
- [ ] Updated `client-id` in application.properties
- [ ] Updated `client-secret` in application.properties
- [ ] Ran `mvn clean install`
- [ ] App starts without errors
- [ ] See "Login with Google" button at /login
- [ ] Clicked button and successfully logged in

---

## 🔑 Configuration Properties

```properties
# Client Registration
spring.security.oauth2.client.registration.google.client-id=YOUR_CLIENT_ID
spring.security.oauth2.client.registration.google.client-secret=YOUR_CLIENT_SECRET
spring.security.oauth2.client.registration.google.scope=email,profile
spring.security.oauth2.client.registration.google.redirect-uri={baseUrl}/login/oauth2/code/google

# Provider Configuration
spring.security.oauth2.client.provider.google.authorization-uri=https://accounts.google.com/o/oauth2/v2/auth
spring.security.oauth2.client.provider.google.token-uri=https://www.googleapis.com/oauth2/v4/token
spring.security.oauth2.client.provider.google.user-info-uri=https://www.googleapis.com/oauth2/v2/userinfo
spring.security.oauth2.client.provider.google.user-name-attribute=sub
```

---

## 🛠️ Code Changes Summary

| File | Change | Lines |
|------|--------|-------|
| pom.xml | +1 dependency | +4 |
| User.java | +3 fields + getters/setters | +10 |
| UserRepository.java | +1 method | +1 |
| SecurityConfig.java | +OAuth2 config + dependencies | +8 |
| OAuth2UserService.java | NEW CLASS | 60 |
| CustomOAuth2UserService.java | NEW CLASS | 30 |
| login.html | +Facebook button + Font Awesome | +6 |
| application.properties | +OAuth2 config | +8 |
| V3__oauth2_facebook_support.sql | NEW MIGRATION | 8 |

**Total**: 9 files, ~135 lines added

---

## 🔄 User Registration Flow

```
User → Facebook Button → Facebook Login → Permission → App Callback
                                                              ↓
                                      OAuth2UserService.processOAuth2User()
                                              ↓
                                    Create or Find User
                                              ↓
                                     Set auth_provider
                                              ↓
                                     Save to Database
                                              ↓
                                        Logged In ✅
```

---

## 📊 Database Schema Changes

### New Columns Added to `users` table:
```sql
auth_provider VARCHAR(50)  -- LOCAL, FACEBOOK, GOOGLE, etc.
provider_id VARCHAR(255)   -- Facebook user ID
password NULLABLE          -- NULL for OAuth2 users
```

### New Index:
```sql
CREATE INDEX idx_auth_provider_provider_id 
ON users(auth_provider, provider_id);
```

---

## 🚨 Common Errors & Fixes

| Error | Cause | Fix |
|-------|-------|-----|
| `Invalid OAuth redirect URI` | URI doesn't match Facebook settings | Check Facebook App → Facebook Login → Settings |
| `Can't see button` | CSS not loaded | Hard refresh (Ctrl+F5) |
| `Application error` | Wrong credentials | Verify App ID & Secret in application.properties |
| `Email not available` | User privacy settings | Request additional Facebook permissions |
| `Build fails` | Missing dependency | Run `mvn clean install` |

---

## 🔐 Production Checklist

- [ ] Using environment variables for credentials
- [ ] HTTPS enabled on production domain
- [ ] OAuth redirect URI updated to production domain
- [ ] Tested complete login flow
- [ ] Monitoring/logging configured
- [ ] Database backup created
- [ ] Rollback plan documented

---

## 📚 Documentation Files

| File | Purpose | Time |
|------|---------|------|
| **FACEBOOK_LOGIN_README.md** | Overview & quick start | 2 min |
| **CONFIG_CHECKLIST.md** | Step-by-step setup | 5 min |
| **FACEBOOK_OAUTH2_SETUP.md** | Detailed guide | 10 min |
| **OAUTH2_QUICKSTART.md** | Quick reference | 3 min |
| **ARCHITECTURE_DIAGRAMS.md** | System diagrams | 8 min |
| **IMPLEMENTATION_SUMMARY.md** | Technical details | 10 min |

---

## 🧪 Quick Test Steps

```
1. Open http://localhost:8080/login
2. Look for "Login with Facebook" button
3. Click button
4. Login with Facebook account
5. Grant app permissions
6. Should redirect to home page
7. Check you're logged in
8. Click profile → logout
9. Repeat login to verify it works again
```

---

## 🔗 Important URLs

| URL | Purpose |
|-----|---------|
| `http://localhost:8080/login` | Login page |
| `http://localhost:8080/oauth2/authorization/facebook` | Start Facebook login |
| `http://localhost:8080/login/oauth2/code/facebook` | Facebook callback |
| `https://developers.facebook.com/` | Facebook Developer Console |
| `https://www.facebook.com/v18.0/dialog/oauth` | Facebook auth endpoint |

---

## 💾 Key Code Snippets

### SecurityConfig.java - OAuth2 Configuration
```java
.oauth2Login(oauth2 -> oauth2
    .loginPage("/login")
    .defaultSuccessUrl("/", true)
    .userInfoEndpoint(userInfo -> userInfo
        .oauth2UserService(customOAuth2UserService)
    )
)
```

### OAuth2UserService.java - User Processing
```java
public User processOAuth2User(String provider, OAuth2User oAuth2User) {
    // Extract user info from OAuth2 provider
    // Create or find existing user
    // Return configured user
}
```

### login.html - Facebook Button
```html
<a th:href="@{/oauth2/authorization/facebook}" 
   class="btn btn-primary w-100" 
   style="background-color: #1877F2;">
    <i class="fab fa-facebook-f"></i> Login with Facebook
</a>
```

---

## 📈 What's New

### For Users
- ✨ Can log in with Facebook account
- ✨ One-click authentication
- ✨ Fast and secure

### For Developers
- 2 new service classes
- OAuth2 security configuration
- Automatic user creation
- Email-based user linking

### For Database
- 2 new columns to users table
- 1 new index for OAuth2 lookups
- Nullable password field

---

## ⏱️ Time Estimates

| Task | Time |
|------|------|
| Read this card | 3 min |
| Create Facebook App | 5 min |
| Update configuration | 2 min |
| Build & run | 3-5 min |
| Test login | 3 min |
| **Total** | **~20 min** |

---

## 🎯 Success Criteria

✅ Application builds without errors  
✅ Login page shows Facebook button  
✅ Can click button without errors  
✅ Redirects to Facebook  
✅ Can authorize app  
✅ Redirected back to app  
✅ Logged in successfully  
✅ Can access home page  
✅ Database shows new user with auth_provider = FACEBOOK  

---

## 🆘 Need Help?

1. **Configuration Questions** → Read [CONFIG_CHECKLIST.md](CONFIG_CHECKLIST.md)
2. **Facebook Setup** → Read [FACEBOOK_OAUTH2_SETUP.md](FACEBOOK_OAUTH2_SETUP.md)
3. **Architecture Questions** → Read [ARCHITECTURE_DIAGRAMS.md](ARCHITECTURE_DIAGRAMS.md)
4. **Technical Details** → Read [IMPLEMENTATION_SUMMARY.md](IMPLEMENTATION_SUMMARY.md)
5. **Errors** → Check [CONFIG_CHECKLIST.md](CONFIG_CHECKLIST.md) troubleshooting section

---

## 📱 Browser Support

✅ Chrome  
✅ Firefox  
✅ Safari  
✅ Edge  
✅ Mobile browsers  

---

**Ready to get started? Follow the [CONFIG_CHECKLIST.md](CONFIG_CHECKLIST.md) for step-by-step instructions!**

Last Updated: January 4, 2026  
Status: ✅ Complete & Ready for Testing

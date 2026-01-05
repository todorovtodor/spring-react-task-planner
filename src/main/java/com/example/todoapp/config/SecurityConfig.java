package com.example.todoapp.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import com.example.todoapp.service.OAuth2UserService;
import com.example.todoapp.repository.UserRepository;
import com.example.todoapp.model.User;
import java.util.Arrays;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final Logger logger = LoggerFactory.getLogger(SecurityConfig.class);

    private final UserDetailsService userDetailsService;
    private final OAuth2UserService oAuth2UserService;
    private final CustomOAuth2UserService customOAuth2UserService;
    private final CustomOidcUserService customOidcUserService;
    private final org.springframework.security.oauth2.client.registration.ClientRegistrationRepository clientRegistrationRepository;
    private final CustomAuthorizationRequestResolver customAuthorizationRequestResolver;
    private final UserRepository userRepository;

    public SecurityConfig(
            UserDetailsService uds,
            OAuth2UserService oAuth2UserService,
            CustomOAuth2UserService customOAuth2UserService,
            CustomOidcUserService customOidcUserService,
            org.springframework.security.oauth2.client.registration.ClientRegistrationRepository clientRegistrationRepository,
            CustomAuthorizationRequestResolver customAuthorizationRequestResolver,
            UserRepository userRepository) {
        this.userDetailsService = uds;
        this.oAuth2UserService = oAuth2UserService;
        this.customOAuth2UserService = customOAuth2UserService;
        this.customOidcUserService = customOidcUserService;
        this.clientRegistrationRepository = clientRegistrationRepository;
        this.customAuthorizationRequestResolver = customAuthorizationRequestResolver;
        this.userRepository = userRepository;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/login", "/api/auth/register", "/oauth2/**", "/login/**").permitAll()
                .requestMatchers("/api/**").permitAll()
                .anyRequest().denyAll()
            )
            .httpBasic().disable()
            .formLogin().disable()
            .logout().disable()
            .oauth2Login(oauth2 -> oauth2
                .authorizationEndpoint(authz -> authz
                    .baseUri("/oauth2/authorization")
                )
                .redirectionEndpoint(redir -> redir
                    .baseUri("/login/oauth2/code/*")
                )
                .userInfoEndpoint(userInfo -> userInfo
                    .userService(customOAuth2UserService)
                    .oidcUserService(customOidcUserService)
                )
                .successHandler((request, response, authentication) -> {
                    try {
                        logger.info("OAuth2 success handler called");
                        logger.info("Authentication principal: {}", authentication.getName());
                        logger.info("Authentication details: {}", authentication.getPrincipal());
                        
                        // Get the OAuth2User from authentication
                        org.springframework.security.oauth2.core.user.OAuth2User principal = null;
                        if (authentication.getPrincipal() instanceof org.springframework.security.oauth2.core.user.OAuth2User) {
                            principal = (org.springframework.security.oauth2.core.user.OAuth2User) authentication.getPrincipal();
                        }
                        
                        String username = null;
                        if (principal != null && principal.getAttributes().containsKey("app_username")) {
                            username = (String) principal.getAttributes().get("app_username");
                            logger.info("Found app_username: {}", username);
                        } else {
                            username = authentication.getName();
                            logger.info("Using authentication name: {}", username);
                        }
                        
                        // Look up user by username
                        User user = userRepository.findByUsername(username).orElse(null);
                        
                        if (user == null) {
                            logger.warn("User not found for username: {}", username);
                            response.sendRedirect("http://localhost:5173/login?error=user_not_found");
                            return;
                        }
                        
                        logger.info("User found: {} with email: {}", user.getUsername(), user.getEmail());
                        String userJson = java.util.Base64.getEncoder().encodeToString(
                            ("{\"id\":" + user.getId() + ",\"username\":\"" + user.getUsername() + "\",\"email\":\"" + user.getEmail() + "\"}").getBytes()
                        );
                        
                        // Try to get the referer origin from request, fallback to localhost:5173
                        String origin = request.getHeader("Referer");
                        String redirectUrl = "http://localhost:5173/?u=" + userJson;
                        if (origin != null && origin.contains("localhost")) {
                            redirectUrl = origin.replaceAll("\\?.*", "").replaceAll("/$", "") + "/?u=" + userJson;
                        }
                        logger.info("Redirecting to: {}", redirectUrl);
                        response.sendRedirect(redirectUrl);
                    } catch (Exception e) {
                        logger.error("Failed to handle OAuth2 login success", e);
                        try {
                            response.sendRedirect("http://localhost:5173/login?error=internal_error");
                        } catch (java.io.IOException ioe) {
                            logger.error("Failed to redirect after error", ioe);
                        }
                    }
                })
                .failureHandler((request, response, exception) -> {
                    logger.error("OAuth2 login failed", exception);
                    try {
                        response.sendRedirect("http://localhost:5173/login?error=oauth2_failed");
                    } catch (java.io.IOException e) {
                        logger.error("Failed to redirect after OAuth2 failure", e);
                    }
                })
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) -> {
                    response.setStatus(HttpStatus.UNAUTHORIZED.value());
                    response.setContentType("application/json");
                    response.getWriter().write("{\"message\":\"Unauthorized\"}");
                })
            );
        return http.build();
    }

    @Bean
    public AuthenticationManager authManager(HttpSecurity http) throws Exception {
        AuthenticationManagerBuilder authBuilder =
                http.getSharedObject(AuthenticationManagerBuilder.class);
        authBuilder
                .userDetailsService(userDetailsService)
                .passwordEncoder(passwordEncoder());
        return authBuilder.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        // Allow localhost on any port for development
        configuration.setAllowedOriginPatterns(java.util.List.of("http://localhost:*"));
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS", "HEAD"));
        configuration.setAllowedHeaders(Arrays.asList("*"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}

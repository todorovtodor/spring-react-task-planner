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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.example.todoapp.service.OAuth2UserService;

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

        public SecurityConfig(UserDetailsService uds, OAuth2UserService oAuth2UserService, CustomOAuth2UserService customOAuth2UserService, CustomOidcUserService customOidcUserService, org.springframework.security.oauth2.client.registration.ClientRegistrationRepository clientRegistrationRepository, CustomAuthorizationRequestResolver customAuthorizationRequestResolver) {
                this.userDetailsService = uds;
                this.oAuth2UserService = oAuth2UserService;
                this.customOAuth2UserService = customOAuth2UserService;
                this.customOidcUserService = customOidcUserService;
                this.clientRegistrationRepository = clientRegistrationRepository;
                this.customAuthorizationRequestResolver = customAuthorizationRequestResolver;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/register", "/login", "/css/**", "/js/**", "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs/**",
                                "/webjars/swagger-ui/**", "/test-mail").permitAll()
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .defaultSuccessUrl("/", true)
                        .failureUrl("/login?error")
                        .permitAll()
                )
                .oauth2Login(oauth2 -> oauth2
                        .loginPage("/login")
                        .defaultSuccessUrl("/", true)
                        .failureHandler((request, response, exception) -> {
                            logger.error("OAuth2 login failed", exception);
                            try {
                                try {
                                    request.getSession().setAttribute("oauth2_error", exception.getMessage());
                                } catch (IllegalStateException ise) {
                                    logger.debug("Session not available to store oauth2_error", ise);
                                }
                                response.sendRedirect("/login?error");
                            } catch (java.io.IOException io) {
                                logger.error("Failed to redirect after OAuth2 failure", io);
                            }
                        })
                        .authorizationEndpoint(authz -> authz.authorizationRequestResolver(customAuthorizationRequestResolver))
                        .userInfoEndpoint(userInfo -> userInfo
                                .userService(customOAuth2UserService)
                                .oidcUserService(customOidcUserService)
                        )
                )
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .permitAll()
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
}
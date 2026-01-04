package com.example.todoapp.config;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Arrays;

@Component
public class OAuth2DebugFilter implements Filter {
    private static final Logger logger = LoggerFactory.getLogger(OAuth2DebugFilter.class);

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        if (request instanceof HttpServletRequest req) {
            String uri = req.getRequestURI();
            // Log any login/oauth2 related requests to capture the callback even if path differs
            if (uri != null && (uri.contains("/login") || uri.contains("/oauth2"))) {
                logger.info("== OAuth2/Login Related Request == URI={} Method={} Query={}", uri, req.getMethod(), req.getQueryString());
                req.getParameterMap().forEach((k, v) -> logger.info("param {}={}", k, Arrays.toString(v)));
                try {
                    logger.info("Session id={}, requestedSessionId={}", req.getSession(false) != null ? req.getSession(false).getId() : "<no-session>", req.getRequestedSessionId());
                } catch (IllegalStateException ise) {
                    logger.info("Session unavailable: {}", ise.getMessage());
                }
            }
        }
        chain.doFilter(request, response);
    }
}

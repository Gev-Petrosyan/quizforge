package com.quizforge.auth.web;

import com.quizforge.auth.service.SessionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates requests that carry a valid bearer token by storing the session's
 * {@link com.quizforge.profile.web.CurrentProfile} as the security principal. A missing or invalid token
 * leaves the request anonymous; the filter chain then decides whether the endpoint needs a sign-in.
 *
 * <p>Deliberately not a Spring bean: as a bean, Spring Boot would also register it as a plain servlet filter
 * and it would run twice.
 */
class BearerTokenAuthenticationFilter extends OncePerRequestFilter {

    private final SessionService sessionService;

    BearerTokenAuthenticationFilter(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        BearerTokens.extract(request.getHeader(HttpHeaders.AUTHORIZATION))
                .flatMap(sessionService::authenticate)
                .ifPresent(profile -> {
                    // The three-argument constructor marks the token as authenticated.
                    var authentication = new UsernamePasswordAuthenticationToken(profile, null, List.of());
                    SecurityContext context = SecurityContextHolder.createEmptyContext();
                    context.setAuthentication(authentication);
                    SecurityContextHolder.setContext(context);
                });
        chain.doFilter(request, response);
    }
}

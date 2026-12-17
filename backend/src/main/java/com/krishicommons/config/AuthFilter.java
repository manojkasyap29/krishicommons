package com.krishicommons.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Reads the bearer token and populates {@link CurrentUser}. It never rejects a request —
 * endpoints that require a signed-in profile assert that themselves, which keeps public
 * reads (browsing communities, posts and knowledge cards) open to anonymous visitors.
 */
@Component
@Order(2)
public class AuthFilter extends OncePerRequestFilter {

    private final TokenService tokens;

    public AuthFilter(TokenService tokens) {
        this.tokens = tokens;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        try {
            String header = request.getHeader("Authorization");
            if (header != null && header.startsWith("Bearer ")) {
                String profileId = tokens.verify(header.substring(7).trim());
                if (profileId != null) {
                    CurrentUser.set(profileId);
                }
            }
            chain.doFilter(request, response);
        } finally {
            CurrentUser.clear();
        }
    }
}

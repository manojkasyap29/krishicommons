package com.krishicommons.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-caller token-bucket rate limiting, keyed by bearer token when signed in and by
 * client IP otherwise. Buckets live in memory here; the architecture doc moves them to
 * Redis once more than one backend instance runs.
 */
@Component
@Order(1)
public class RateLimitFilter extends OncePerRequestFilter {

    private record Rule(String name, int capacity, long windowMs) {
    }

    private static final Rule OTP_REQUEST = new Rule("otp-request", 3, 15 * 60_000L);
    private static final Rule OTP_VERIFY = new Rule("otp-verify", 8, 15 * 60_000L);
    private static final Rule LOGIN = new Rule("login", 20, 15 * 60_000L);
    private static final Rule UPLOAD = new Rule("upload", 10, 10 * 60_000L);
    private static final Rule WRITE = new Rule("write", 20, 60_000L);
    private static final Rule READ = new Rule("read", 240, 60_000L);

    private final Map<String, TokenBucket> buckets = new ConcurrentHashMap<>();
    private final boolean enabled;

    public RateLimitFilter(@Value("${krishi.ratelimit.enabled:true}") boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !enabled
                || "OPTIONS".equalsIgnoreCase(request.getMethod())
                || !path.startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        Rule rule = ruleFor(request);
        String key = rule.name() + ":" + caller(request);

        TokenBucket bucket = buckets.computeIfAbsent(key,
                k -> new TokenBucket(rule.capacity(), rule.windowMs()));

        if (!bucket.tryConsume()) {
            long retryAfter = bucket.retryAfterSeconds();
            response.setStatus(429);
            response.setContentType("application/json");
            response.setHeader("Retry-After", String.valueOf(retryAfter));
            response.setHeader("X-RateLimit-Remaining", "0");
            response.getWriter().write("{\"error\":{\"code\":\"rate_limited\",\"message\":"
                    + "\"Too many requests. Please wait " + retryAfter + "s and try again.\"}}");
            return;
        }

        response.setHeader("X-RateLimit-Remaining", String.valueOf(bucket.remaining()));
        pruneIfLarge();
        chain.doFilter(request, response);
    }

    private Rule ruleFor(HttpServletRequest request) {
        String path = request.getRequestURI();
        String method = request.getMethod();

        if (path.startsWith("/api/v1/auth/otp/request")) return OTP_REQUEST;
        if (path.startsWith("/api/v1/auth/otp/verify")) return OTP_VERIFY;
        if (path.startsWith("/api/v1/auth/login")) return LOGIN;
        if (path.startsWith("/api/v1/media") && "POST".equals(method)) return UPLOAD;
        if (!"GET".equals(method)) return WRITE;
        return READ;
    }

    private static String caller(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7).trim();
            if (!token.isEmpty()) {
                return "t" + Integer.toHexString(token.hashCode());
            }
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return "ip" + forwarded.split(",")[0].trim();
        }
        return "ip" + request.getRemoteAddr();
    }

    /** Keeps the in-memory map from growing without bound during a long run. */
    private void pruneIfLarge() {
        if (buckets.size() < 5_000) return;
        long cutoff = System.currentTimeMillis() - 30 * 60_000L;
        buckets.entrySet().removeIf(e -> e.getValue().lastSeenAt() < cutoff);
    }
}

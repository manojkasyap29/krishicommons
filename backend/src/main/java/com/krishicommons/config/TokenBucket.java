package com.krishicommons.config;

/**
 * A single token bucket: {@code capacity} tokens that refill steadily over {@code windowMs}.
 * Allows short bursts while holding the long-run average down.
 */
public class TokenBucket {

    private final int capacity;
    private final double tokensPerMs;

    private double tokens;
    private long lastRefillAt;
    private long lastSeenAt;

    public TokenBucket(int capacity, long windowMs) {
        this.capacity = capacity;
        this.tokensPerMs = (double) capacity / (double) windowMs;
        this.tokens = capacity;
        this.lastRefillAt = System.currentTimeMillis();
        this.lastSeenAt = this.lastRefillAt;
    }

    public synchronized boolean tryConsume() {
        refill();
        lastSeenAt = System.currentTimeMillis();
        if (tokens >= 1d) {
            tokens -= 1d;
            return true;
        }
        return false;
    }

    public synchronized int remaining() {
        refill();
        return (int) Math.floor(tokens);
    }

    /** Seconds until at least one token is available again. */
    public synchronized long retryAfterSeconds() {
        refill();
        if (tokens >= 1d) return 0;
        double missing = 1d - tokens;
        return Math.max(1L, (long) Math.ceil(missing / tokensPerMs / 1000d));
    }

    public synchronized long lastSeenAt() {
        return lastSeenAt;
    }

    private void refill() {
        long now = System.currentTimeMillis();
        long elapsed = now - lastRefillAt;
        if (elapsed > 0) {
            tokens = Math.min(capacity, tokens + elapsed * tokensPerMs);
            lastRefillAt = now;
        }
    }
}

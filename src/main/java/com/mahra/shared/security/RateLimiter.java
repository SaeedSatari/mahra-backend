package com.mahra.shared.security;

import java.time.Duration;

/** Fixed-window rate limiter. Returns false once the limit for the key is exceeded. */
public interface RateLimiter {
    boolean tryAcquire(String key, int maxAttempts, Duration window);
}

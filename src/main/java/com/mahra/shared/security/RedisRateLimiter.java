package com.mahra.shared.security;

import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
class RedisRateLimiter implements RateLimiter {
    private final StringRedisTemplate redis;

    RedisRateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public boolean tryAcquire(String key, int maxAttempts, Duration window) {
        String redisKey = "mahra:rl:" + key;
        Long count = redis.opsForValue().increment(redisKey);
        if (count == null) {
            return false; // fail closed if Redis misbehaves
        }
        Long ttl = redis.getExpire(redisKey);
        if (count == 1L || ttl == null || ttl < 0) {
            redis.expire(redisKey, window);
        }
        return count <= maxAttempts;
    }
}

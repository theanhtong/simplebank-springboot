package com.tongtheanh.simplebank.common;

import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RateLimiter {

    // Counts and sets the expiry in one atomic step.
    // Attempts over the limit do not extend the lock.
    private static final RedisScript<Long> COUNT_ATTEMPT = RedisScript.of("""
            local count = redis.call('INCR', KEYS[1])
            if count <= tonumber(ARGV[1]) then
                redis.call('EXPIRE', KEYS[1], ARGV[2])
            end
            return count
            """, Long.class);

    private final StringRedisTemplate redis;

    public boolean tryAcquire(String key, int limit, Duration window) {
        Long count = redis.execute(COUNT_ATTEMPT, List.of(key),
                String.valueOf(limit), String.valueOf(window.toSeconds()));
        return count <= limit;
    }

    public void reset(String key) {
        redis.delete(key);
    }
}

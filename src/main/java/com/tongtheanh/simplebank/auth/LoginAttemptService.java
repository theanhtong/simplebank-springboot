package com.tongtheanh.simplebank.auth;

import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LoginAttemptService {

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
    private final int maxAttempts;
    private final Duration lockTime;

    public LoginAttemptService(StringRedisTemplate redis,
                               @Value("${app.login.max-attempts}") int maxAttempts,
                               @Value("${app.login.lock-time}") Duration lockTime) {
        this.redis = redis;
        this.maxAttempts = maxAttempts;
        this.lockTime = lockTime;
    }

    // Call before checking the password, so parallel guesses are all counted.
    public void countAttempt(String username) {
        Long count = redis.execute(COUNT_ATTEMPT, List.of(key(username)),
                String.valueOf(maxAttempts), String.valueOf(lockTime.toSeconds()));
        if (count > maxAttempts) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS, "Too many failed attempts, try again later");
        }
    }

    public void reset(String username) {
        redis.delete(key(username));
    }

    private static String key(String username) {
        return "login_fail:" + username;
    }
}

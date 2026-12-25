package com.tongtheanh.simplebank.auth;

import com.tongtheanh.simplebank.common.RateLimiter;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LoginAttemptService {

    private final RateLimiter rateLimiter;
    private final int maxAttempts;
    private final Duration lockTime;

    public LoginAttemptService(RateLimiter rateLimiter,
                               @Value("${app.login.max-attempts}") int maxAttempts,
                               @Value("${app.login.lock-time}") Duration lockTime) {
        this.rateLimiter = rateLimiter;
        this.maxAttempts = maxAttempts;
        this.lockTime = lockTime;
    }

    // Call before checking the password, so parallel guesses are all counted.
    public void countAttempt(String username) {
        if (!rateLimiter.tryAcquire(key(username), maxAttempts, lockTime)) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS, "Too many failed attempts, try again later");
        }
    }

    public void reset(String username) {
        rateLimiter.reset(key(username));
    }

    private static String key(String username) {
        return "login_fail:" + username;
    }
}

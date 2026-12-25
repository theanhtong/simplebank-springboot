package com.tongtheanh.simplebank.auth;

import com.tongtheanh.simplebank.common.RateLimiter;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

// Limits the public endpoints that send emails, so nobody can use them to spam other people.
@Service
public class IpLimitService {

    private final RateLimiter rateLimiter;
    private final int maxRegistrations;
    private final int maxResends;
    private final Duration window;

    public IpLimitService(RateLimiter rateLimiter,
                          @Value("${app.ip-limit.max-registrations}") int maxRegistrations,
                          @Value("${app.ip-limit.max-resends}") int maxResends,
                          @Value("${app.ip-limit.window}") Duration window) {
        this.rateLimiter = rateLimiter;
        this.maxRegistrations = maxRegistrations;
        this.maxResends = maxResends;
        this.window = window;
    }

    public void countRegistration(String clientIp) {
        count("ip_register:" + clientIp, maxRegistrations);
    }

    public void countResend(String clientIp) {
        count("ip_resend:" + clientIp, maxResends);
    }

    private void count(String key, int limit) {
        if (!rateLimiter.tryAcquire(key, limit, window)) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS, "Too many requests, try again later");
        }
    }
}

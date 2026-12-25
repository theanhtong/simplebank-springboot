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
    private final int maxEmailRequests;
    private final Duration window;

    public IpLimitService(RateLimiter rateLimiter,
                          @Value("${app.ip-limit.max-registrations}") int maxRegistrations,
                          @Value("${app.ip-limit.max-email-requests}") int maxEmailRequests,
                          @Value("${app.ip-limit.window}") Duration window) {
        this.rateLimiter = rateLimiter;
        this.maxRegistrations = maxRegistrations;
        this.maxEmailRequests = maxEmailRequests;
        this.window = window;
    }

    public void countRegistration(String clientIp) {
        count("ip_register:" + clientIp, maxRegistrations);
    }

    public void countEmailRequest(String clientIp) {
        count("ip_email:" + clientIp, maxEmailRequests);
    }

    private void count(String key, int limit) {
        if (!rateLimiter.tryAcquire(key, limit, window)) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS, "Too many requests, try again later");
        }
    }
}

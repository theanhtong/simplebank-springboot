package com.tongtheanh.simplebank.email;

import com.tongtheanh.simplebank.common.RateLimiter;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

// Limits how many emails of each type one address can receive.
@Component
public class EmailRequestLimit {

    private final RateLimiter rateLimiter;
    private final int maxRequests;
    private final Duration window;

    public EmailRequestLimit(RateLimiter rateLimiter,
                             @Value("${app.email.max-requests}") int maxRequests,
                             @Value("${app.email.request-window}") Duration window) {
        this.rateLimiter = rateLimiter;
        this.maxRequests = maxRequests;
        this.window = window;
    }

    public void count(EmailJob.Type type, String email) {
        if (!rateLimiter.tryAcquire("email_request:" + type + ":" + email, maxRequests, window)) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS, "Too many emails requested, try again later");
        }
    }
}

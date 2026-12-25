package com.tongtheanh.simplebank.email;

import com.tongtheanh.simplebank.account.Account;
import com.tongtheanh.simplebank.account.AccountRepository;
import com.tongtheanh.simplebank.common.RateLimiter;
import com.tongtheanh.simplebank.common.SecretToken;
import com.tongtheanh.simplebank.user.User;
import com.tongtheanh.simplebank.user.UserRepository;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EmailVerificationService {

    private final EmailVerificationRepository verificationRepository;
    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final EmailSender emailSender;
    private final ApplicationEventPublisher events;
    private final RateLimiter rateLimiter;
    private final TransactionTemplate transaction;
    private final String baseUrl;
    private final Duration linkTtl;
    private final int maxRequests;
    private final Duration requestWindow;

    public EmailVerificationService(EmailVerificationRepository verificationRepository,
                                    UserRepository userRepository,
                                    AccountRepository accountRepository,
                                    EmailSender emailSender,
                                    ApplicationEventPublisher events,
                                    RateLimiter rateLimiter,
                                    TransactionTemplate transaction,
                                    @Value("${app.base-url}") String baseUrl,
                                    @Value("${app.email.link-ttl}") Duration linkTtl,
                                    @Value("${app.email.max-requests}") int maxRequests,
                                    @Value("${app.email.request-window}") Duration requestWindow) {
        this.verificationRepository = verificationRepository;
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.emailSender = emailSender;
        this.events = events;
        this.rateLimiter = rateLimiter;
        this.transaction = transaction;
        this.baseUrl = baseUrl;
        this.linkTtl = linkTtl;
        this.maxRequests = maxRequests;
        this.requestWindow = requestWindow;
    }

    // Never tells the caller whether the email is registered.
    @Transactional
    public void resendLink(String email) {
        if (!rateLimiter.tryAcquire("email_request:" + email, maxRequests, requestWindow)) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS, "Too many emails requested, try again later");
        }
        userRepository.findByEmail(email)
                .filter(user -> !user.isEmailVerified())
                .ifPresent(user -> events.publishEvent(new EmailJob(user.getId())));
    }

    @Transactional
    public void verify(String token) {
        String tokenHash = SecretToken.hash(token);
        EmailVerification verification = verificationRepository.findByTokenHash(tokenHash)
                .orElseThrow(EmailVerificationService::invalidLink);
        User user = userRepository.findByIdForUpdate(verification.getUserId())
                .orElseThrow(EmailVerificationService::invalidLink);
        if (verificationRepository.use(tokenHash, Instant.now()) == 0) {
            throw invalidLink();
        }

        // A second link may have been sent while the first one was being opened.
        if (!user.isEmailVerified()) {
            user.verifyEmail();
            accountRepository.save(new Account(user));
        }
    }

    // Not transactional: a slow email server must not hold a database connection.
    public void sendLink(Long userId) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null || user.isEmailVerified()) {
            return;
        }

        String token = SecretToken.generate();
        transaction.executeWithoutResult(status -> verificationRepository.replace(
                userId, SecretToken.hash(token), Instant.now().plus(linkTtl)));

        emailSender.send(new EmailMessage(user.getEmail(), "Verify your email", """
                Hello %s,

                Open this link to verify your email. It works for %d minutes:
                %s/auth/verify-email?token=%s

                If you did not ask for this, you can ignore this email.
                """.formatted(user.getFullName(), linkTtl.toMinutes(), baseUrl, token)));
    }

    private static ResponseStatusException invalidLink() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired link");
    }
}

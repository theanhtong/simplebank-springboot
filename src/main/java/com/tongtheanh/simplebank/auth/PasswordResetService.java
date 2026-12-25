package com.tongtheanh.simplebank.auth;

import com.tongtheanh.simplebank.common.SecretToken;
import com.tongtheanh.simplebank.email.EmailJob;
import com.tongtheanh.simplebank.email.EmailMessage;
import com.tongtheanh.simplebank.email.EmailRequestLimit;
import com.tongtheanh.simplebank.email.EmailSender;
import com.tongtheanh.simplebank.session.SessionService;
import com.tongtheanh.simplebank.user.User;
import com.tongtheanh.simplebank.user.UserRepository;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PasswordResetService {

    private final PasswordResetRepository resetRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessionService;
    private final LoginAttemptService loginAttemptService;
    private final EmailRequestLimit emailRequestLimit;
    private final EmailSender emailSender;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate transaction;
    private final String baseUrl;
    private final Duration linkTtl;

    public PasswordResetService(PasswordResetRepository resetRepository,
                                UserRepository userRepository,
                                PasswordEncoder passwordEncoder,
                                SessionService sessionService,
                                LoginAttemptService loginAttemptService,
                                EmailRequestLimit emailRequestLimit,
                                EmailSender emailSender,
                                ApplicationEventPublisher events,
                                TransactionTemplate transaction,
                                @Value("${app.base-url}") String baseUrl,
                                @Value("${app.email.link-ttl}") Duration linkTtl) {
        this.resetRepository = resetRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.sessionService = sessionService;
        this.loginAttemptService = loginAttemptService;
        this.emailRequestLimit = emailRequestLimit;
        this.emailSender = emailSender;
        this.events = events;
        this.transaction = transaction;
        this.baseUrl = baseUrl;
        this.linkTtl = linkTtl;
    }

    // Never tells the caller whether the email is registered.
    @Transactional
    public void requestLink(String email) {
        emailRequestLimit.count(EmailJob.Type.RESET_PASSWORD, email);
        userRepository.findByEmail(email)
                .filter(User::isEmailVerified)
                .ifPresent(user -> events.publishEvent(
                        new EmailJob(EmailJob.Type.RESET_PASSWORD, user.getId())));
    }

    @Transactional
    public void reset(String token, String newPassword) {
        String tokenHash = SecretToken.hash(token);
        PasswordReset reset = resetRepository.findByTokenHash(tokenHash)
                .orElseThrow(PasswordResetService::invalidLink);
        User user = userRepository.findByIdForUpdate(reset.getUserId())
                .orElseThrow(PasswordResetService::invalidLink);
        if (resetRepository.use(tokenHash, Instant.now()) == 0) {
            throw invalidLink();
        }

        user.changePassword(passwordEncoder.encode(newPassword));
        sessionService.blockAll(user.getId());
        loginAttemptService.reset(user.getUsername());
    }

    // Not transactional: a slow email server must not hold a database connection.
    public void sendLink(Long userId) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            return;
        }

        String token = SecretToken.generate();
        transaction.executeWithoutResult(status -> resetRepository.replace(
                userId, SecretToken.hash(token), Instant.now().plus(linkTtl)));

        // Browsers never send the part after # to the server, so the token stays out of access logs.
        emailSender.send(new EmailMessage(user.getEmail(), "Reset your password", """
                Hello %s,

                Your username is %s.
                Open this link to choose a new password. It works for %d minutes:
                %s/reset-password.html#token=%s

                If you did not ask for this, you can ignore this email. Your password stays the same.
                """.formatted(user.getFullName(), user.getUsername(), linkTtl.toMinutes(), baseUrl, token)));
    }

    private static ResponseStatusException invalidLink() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired link");
    }
}

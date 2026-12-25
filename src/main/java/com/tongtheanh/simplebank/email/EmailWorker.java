package com.tongtheanh.simplebank.email;

import com.tongtheanh.simplebank.auth.PasswordResetService;
import java.time.Duration;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessage;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class EmailWorker {

    private static final String GROUP = "email_workers";
    private static final String CONSUMER = "worker";

    private final StringRedisTemplate redis;
    private final StreamOperations<String, String, String> stream;
    private final EmailVerificationService emailVerificationService;
    private final PasswordResetService passwordResetService;
    private final int maxAttempts;
    private final Duration retryDelay;
    private boolean groupReady = false;

    public EmailWorker(StringRedisTemplate redis,
                       EmailVerificationService emailVerificationService,
                       PasswordResetService passwordResetService,
                       @Value("${app.email.max-attempts}") int maxAttempts,
                       @Value("${app.email.retry-delay}") Duration retryDelay) {
        this.redis = redis;
        this.stream = redis.opsForStream();
        this.emailVerificationService = emailVerificationService;
        this.passwordResetService = passwordResetService;
        this.maxAttempts = maxAttempts;
        this.retryDelay = retryDelay;
    }

    @Scheduled(initialDelayString = "${app.email.poll-delay}", fixedDelayString = "${app.email.poll-delay}")
    public synchronized void poll() {
        try {
            createGroupIfNeeded();
            retryUnfinishedJobs();
            handleNewJobs();
        } catch (DataAccessException e) {
            groupReady = false;
            log.warn("Could not read email jobs: {}", e.getMessage());
        }
    }

    private void createGroupIfNeeded() {
        if (groupReady) {
            return;
        }
        boolean exists = Boolean.TRUE.equals(redis.hasKey(EmailQueue.STREAM))
                && stream.groups(EmailQueue.STREAM).stream().anyMatch(g -> g.groupName().equals(GROUP));
        if (!exists) {
            stream.createGroup(EmailQueue.STREAM, ReadOffset.from("0"), GROUP);
        }
        groupReady = true;
    }

    private void handleNewJobs() {
        List<MapRecord<String, String, String>> jobs = stream.read(
                Consumer.from(GROUP, CONSUMER),
                StreamReadOptions.empty().count(10),
                StreamOffset.create(EmailQueue.STREAM, ReadOffset.lastConsumed()));
        jobs.forEach(this::handle);
    }

    // A job stays pending until it is acknowledged: the email failed, or the app stopped halfway.
    private void retryUnfinishedJobs() {
        for (PendingMessage job : stream.pending(EmailQueue.STREAM, GROUP, Range.unbounded(), 100)) {
            if (job.getElapsedTimeSinceLastDelivery().compareTo(retryDelay) < 0) {
                continue;
            }
            if (job.getTotalDeliveryCount() >= maxAttempts) {
                log.error("Gave up on email job {} after {} attempts", job.getId(), maxAttempts);
                finish(job.getId());
                continue;
            }
            stream.claim(EmailQueue.STREAM, GROUP, CONSUMER, retryDelay, job.getId()).forEach(this::handle);
        }
    }

    private void handle(MapRecord<String, String, String> record) {
        try {
            EmailJob job = EmailJob.fromMap(record.getValue());
            switch (job.type()) {
                case VERIFY_EMAIL -> emailVerificationService.sendLink(job.userId());
                case RESET_PASSWORD -> passwordResetService.sendLink(job.userId());
            }
        } catch (RuntimeException e) {
            log.warn("Email job {} failed, will retry", record.getId(), e);
            return;
        }
        finish(record.getId());
    }

    private void finish(RecordId id) {
        stream.acknowledge(EmailQueue.STREAM, GROUP, id);
        stream.delete(EmailQueue.STREAM, id);
    }
}

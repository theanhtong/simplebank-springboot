package com.tongtheanh.simplebank.user;

import java.time.Duration;
import java.time.Instant;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// Frees the username and email of people who never verified, for example after a typo.
@Slf4j
@Component
public class UnverifiedUserCleanupJob {

    private final UserRepository userRepository;
    private final Duration ttl;

    public UnverifiedUserCleanupJob(UserRepository userRepository,
                                    @Value("${app.unverified-user-ttl}") Duration ttl) {
        this.userRepository = userRepository;
        this.ttl = ttl;
    }

    @Scheduled(cron = "${app.unverified-user-cleanup-cron}")
    @Transactional
    public void deleteUnverifiedUsers() {
        int deleted = userRepository.deleteUnverifiedCreatedBefore(Instant.now().minus(ttl));
        log.info("Deleted {} unverified users", deleted);
    }
}

package com.tongtheanh.simplebank.session;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class SessionCleanupJob {

    private final SessionService sessionService;

    @Scheduled(cron = "${app.session-cleanup-cron}")
    public void deleteExpiredSessions() {
        int deleted = sessionService.deleteExpired();
        log.info("Deleted {} expired sessions", deleted);
    }
}

package com.tongtheanh.simplebank.email;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmailQueue {

    public static final String STREAM = "email_jobs";

    private final StringRedisTemplate redis;

    // Runs after the commit, so the worker never sees a user that is not saved yet.
    @TransactionalEventListener
    public void add(EmailJob job) {
        try {
            redis.opsForStream().add(STREAM, job.toMap());
        } catch (DataAccessException e) {
            // The data is already saved. The user can ask for a new email later.
            log.error("Could not queue {} email for user {}", job.type(), job.userId(), e);
        }
    }
}

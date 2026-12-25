package com.tongtheanh.simplebank.session;

import com.tongtheanh.simplebank.common.SecretToken;
import com.tongtheanh.simplebank.user.User;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SessionService {

    private final SessionRepository sessionRepository;
    private final Duration refreshTokenTtl;

    public SessionService(SessionRepository sessionRepository,
                          @Value("${app.refresh-token-ttl}") Duration refreshTokenTtl) {
        this.sessionRepository = sessionRepository;
        this.refreshTokenTtl = refreshTokenTtl;
    }

    @Transactional
    public String create(User user, String userAgent, String clientIp) {
        String refreshToken = SecretToken.generate();

        sessionRepository.save(new Session(
                user,
                SecretToken.hash(refreshToken),
                truncate(userAgent, 500),
                truncate(clientIp, 45),
                Instant.now().plus(refreshTokenTtl)));
        return refreshToken;
    }

    @Transactional(readOnly = true)
    public User getUser(String refreshToken) {
        return sessionRepository.findWithUserByHash(SecretToken.hash(refreshToken))
                .filter(Session::isActive)
                .map(Session::getUser)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
    }

    @Transactional
    public void block(String refreshToken) {
        sessionRepository.blockByHash(SecretToken.hash(refreshToken));
    }

    @Transactional
    public void blockAll(Long userId) {
        sessionRepository.blockByUserId(userId);
    }

    @Transactional
    public int deleteExpired() {
        return sessionRepository.deleteExpiredBefore(Instant.now());
    }

    private static String truncate(String value, int maxLength) {
        return value == null || value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}

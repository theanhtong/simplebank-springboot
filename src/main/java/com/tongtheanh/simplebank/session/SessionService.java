package com.tongtheanh.simplebank.session;

import com.tongtheanh.simplebank.user.User;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SessionService {

    private final SessionRepository sessionRepository;
    private final Duration refreshTokenTtl;
    private final SecureRandom random = new SecureRandom();

    public SessionService(SessionRepository sessionRepository,
                          @Value("${app.refresh-token-ttl}") Duration refreshTokenTtl) {
        this.sessionRepository = sessionRepository;
        this.refreshTokenTtl = refreshTokenTtl;
    }

    @Transactional
    public String create(User user, String userAgent, String clientIp) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        sessionRepository.save(new Session(
                user,
                hash(refreshToken),
                truncate(userAgent, 500),
                truncate(clientIp, 45),
                Instant.now().plus(refreshTokenTtl)));
        return refreshToken;
    }

    @Transactional(readOnly = true)
    public User getUser(String refreshToken) {
        return sessionRepository.findWithUserByHash(hash(refreshToken))
                .filter(Session::isActive)
                .map(Session::getUser)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
    }

    @Transactional
    public void block(String refreshToken) {
        sessionRepository.blockByHash(hash(refreshToken));
    }

    @Transactional
    public void blockAll(Long userId) {
        sessionRepository.blockByUserId(userId);
    }

    @Transactional
    public int deleteExpired() {
        return sessionRepository.deleteExpiredBefore(Instant.now());
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private static String truncate(String value, int maxLength) {
        return value == null || value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}

package com.tongtheanh.simplebank.session;

import com.tongtheanh.simplebank.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "sessions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Session {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    private String refreshTokenHash;

    private String userAgent;

    private String clientIp;

    @Column(name = "is_blocked")
    private boolean blocked = false;

    private Instant expiresAt;

    private Instant createdAt = Instant.now();

    public Session(User user, String refreshTokenHash, String userAgent, String clientIp, Instant expiresAt) {
        this.user = user;
        this.refreshTokenHash = refreshTokenHash;
        this.userAgent = userAgent;
        this.clientIp = clientIp;
        this.expiresAt = expiresAt;
    }

    public boolean isActive() {
        return !blocked && Instant.now().isBefore(expiresAt);
    }
}

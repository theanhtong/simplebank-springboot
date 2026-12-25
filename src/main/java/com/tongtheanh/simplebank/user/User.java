package com.tongtheanh.simplebank.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String username;

    private String hashedPassword;

    private String fullName;

    private String email;

    @Column(name = "is_email_verified")
    private boolean emailVerified = false;

    @Enumerated(EnumType.STRING)
    private Role role = Role.DEPOSITOR;

    private Instant createdAt = Instant.now();

    public User(String username, String hashedPassword, String fullName, String email) {
        this.username = username;
        this.hashedPassword = hashedPassword;
        this.fullName = fullName;
        this.email = email;
    }

    public void updateProfile(String fullName) {
        this.fullName = fullName;
    }

    public void verifyEmail() {
        this.emailVerified = true;
    }

    public void changePassword(String hashedPassword) {
        this.hashedPassword = hashedPassword;
    }
}

package com.tongtheanh.simplebank.email;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmailVerificationRepository extends JpaRepository<EmailVerification, Long> {

    Optional<EmailVerification> findByTokenHash(String tokenHash);

    @Modifying
    @Query(nativeQuery = true, value = """
            insert into email_verifications (user_id, token_hash, expires_at)
            values (:userId, :tokenHash, :expiresAt)
            on conflict (user_id) do update
            set token_hash = excluded.token_hash, expires_at = excluded.expires_at""")
    void replace(@Param("userId") Long userId, @Param("tokenHash") String tokenHash,
                 @Param("expiresAt") Instant expiresAt);

    // Returns 0 when the link expired or another request used it first.
    @Modifying
    @Query("delete from EmailVerification v where v.tokenHash = :tokenHash and v.expiresAt > :now")
    int use(@Param("tokenHash") String tokenHash, @Param("now") Instant now);
}

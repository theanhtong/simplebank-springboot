package com.tongtheanh.simplebank.session;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SessionRepository extends JpaRepository<Session, UUID> {

    @Query("select s from Session s join fetch s.user where s.refreshTokenHash = :hash")
    Optional<Session> findWithUserByHash(@Param("hash") String hash);

    @Modifying
    @Query("update Session s set s.blocked = true where s.refreshTokenHash = :hash")
    void blockByHash(@Param("hash") String hash);

    @Modifying
    @Query("update Session s set s.blocked = true where s.user.id = :userId and s.blocked = false")
    void blockByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("delete from Session s where s.expiresAt < :now")
    int deleteExpiredBefore(@Param("now") Instant now);
}

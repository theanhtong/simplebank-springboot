package com.tongtheanh.simplebank.transfer;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransferRepository extends JpaRepository<Transfer, Long> {

    Optional<Transfer> findByFromAccountIdAndIdempotencyKey(Long fromAccountId, UUID idempotencyKey);
}

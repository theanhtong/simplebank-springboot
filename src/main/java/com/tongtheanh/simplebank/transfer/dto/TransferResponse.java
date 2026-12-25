package com.tongtheanh.simplebank.transfer.dto;

import com.tongtheanh.simplebank.transfer.Transfer;
import java.time.Instant;

// balance is the sender's balance after the transfer. Never expose the receiver's balance.
public record TransferResponse(
        Long id,
        Long fromAccountId,
        Long toAccountId,
        long amount,
        long balance,
        Instant createdAt) {

    public static TransferResponse from(Transfer transfer) {
        return new TransferResponse(
                transfer.getId(),
                transfer.getFromAccount().getId(),
                transfer.getToAccount().getId(),
                transfer.getAmount(),
                transfer.getFromAccount().getBalance(),
                transfer.getCreatedAt());
    }
}

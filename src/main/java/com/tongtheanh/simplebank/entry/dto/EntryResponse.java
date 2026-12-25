package com.tongtheanh.simplebank.entry.dto;

import com.tongtheanh.simplebank.account.Account;
import com.tongtheanh.simplebank.entry.Entry;
import com.tongtheanh.simplebank.entry.EntryType;
import java.time.Instant;

// A positive amount is money in, a negative amount is money out.
public record EntryResponse(
        Long id,
        EntryType type,
        long amount,
        Instant createdAt,
        CounterpartyResponse counterparty) {

    public static EntryResponse from(Entry entry) {
        Account counterparty = entry.getCounterparty();
        return new EntryResponse(
                entry.getId(),
                entry.getType(),
                entry.getAmount(),
                entry.getCreatedAt(),
                counterparty == null ? null : CounterpartyResponse.from(counterparty));
    }
}

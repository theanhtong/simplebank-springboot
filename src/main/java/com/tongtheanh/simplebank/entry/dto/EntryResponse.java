package com.tongtheanh.simplebank.entry.dto;

import com.tongtheanh.simplebank.entry.Entry;
import com.tongtheanh.simplebank.entry.EntryType;
import java.time.Instant;

// A positive amount is money in, a negative amount is money out.
public record EntryResponse(Long id, EntryType type, long amount, Instant createdAt) {

    public static EntryResponse from(Entry entry) {
        return new EntryResponse(
                entry.getId(), entry.getType(), entry.getAmount(), entry.getCreatedAt());
    }
}

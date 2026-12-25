package com.tongtheanh.simplebank.transfer.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record TransferRequest(
        @NotNull Long toAccountId,
        @NotNull @Positive @Max(1_000_000_000) Long amount) {
}

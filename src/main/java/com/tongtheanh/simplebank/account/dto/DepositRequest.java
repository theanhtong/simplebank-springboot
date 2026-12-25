package com.tongtheanh.simplebank.account.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record DepositRequest(@NotNull @Positive @Max(1_000_000_000) Long amount) {
}

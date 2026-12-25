package com.tongtheanh.simplebank.auth.dto;

import com.tongtheanh.simplebank.common.MaxBytes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank String token,
        @NotBlank @Size(min = 8, max = 72) @MaxBytes(72) String newPassword) {
}

package com.tongtheanh.simplebank.auth.dto;

import com.tongtheanh.simplebank.common.MaxBytes;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Pattern(regexp = "^[a-z0-9_]{3,50}$",
                message = "must be 3 to 50 characters: a-z, 0-9 or _") String username,
        @NotBlank @Size(min = 8, max = 72) @MaxBytes(72) String password,
        @NotBlank @Size(max = 100) String fullName,
        @NotBlank @Email @Size(max = 255) String email) {
}
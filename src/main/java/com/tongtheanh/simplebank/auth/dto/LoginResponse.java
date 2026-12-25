package com.tongtheanh.simplebank.auth.dto;

import com.tongtheanh.simplebank.user.UserResponse;

public record LoginResponse(String accessToken, String refreshToken, UserResponse user) {
}

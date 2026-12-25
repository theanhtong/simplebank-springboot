package com.tongtheanh.simplebank.auth;

import com.tongtheanh.simplebank.auth.dto.AccessTokenResponse;
import com.tongtheanh.simplebank.auth.dto.ChangePasswordRequest;
import com.tongtheanh.simplebank.auth.dto.LoginRequest;
import com.tongtheanh.simplebank.auth.dto.LoginResponse;
import com.tongtheanh.simplebank.auth.dto.RefreshTokenRequest;
import com.tongtheanh.simplebank.auth.dto.RegisterRequest;
import com.tongtheanh.simplebank.user.UserResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@SecurityRequirements
public class AuthController {
    private final AuthService authService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return authService.login(request, http.getHeader(HttpHeaders.USER_AGENT), http.getRemoteAddr());
    }

    @PostMapping("/refresh")
    public AccessTokenResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request.refreshToken());
    }

    @PostMapping("/change-password")
    @SecurityRequirement(name = "bearerAuth")
    public LoginResponse changePassword(@AuthenticationPrincipal Jwt jwt,
                                        @Valid @RequestBody ChangePasswordRequest request,
                                        HttpServletRequest http) {
        return authService.changePassword(Long.valueOf(jwt.getSubject()), request,
                http.getHeader(HttpHeaders.USER_AGENT), http.getRemoteAddr());
    }
}

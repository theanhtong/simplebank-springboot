package com.tongtheanh.simplebank.auth;

import com.tongtheanh.simplebank.auth.dto.AccessTokenResponse;
import com.tongtheanh.simplebank.auth.dto.ChangePasswordRequest;
import com.tongtheanh.simplebank.auth.dto.ForgotPasswordRequest;
import com.tongtheanh.simplebank.auth.dto.LoginRequest;
import com.tongtheanh.simplebank.auth.dto.LoginResponse;
import com.tongtheanh.simplebank.auth.dto.RefreshTokenRequest;
import com.tongtheanh.simplebank.auth.dto.RegisterRequest;
import com.tongtheanh.simplebank.auth.dto.ResendVerificationRequest;
import com.tongtheanh.simplebank.auth.dto.ResetPasswordRequest;
import com.tongtheanh.simplebank.email.EmailVerificationService;
import com.tongtheanh.simplebank.user.UserResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Locale;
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
    private final IpLimitService ipLimitService;
    private final EmailVerificationService emailVerificationService;
    private final PasswordResetService passwordResetService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
        ipLimitService.countRegistration(http.getRemoteAddr());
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

    @GetMapping("/verify-email")
    public String verifyEmail(@RequestParam String token) {
        emailVerificationService.verify(token);
        return "Your email is verified. You can close this page.";
    }

    @PostMapping("/resend-verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void resendVerification(@Valid @RequestBody ResendVerificationRequest request, HttpServletRequest http) {
        ipLimitService.countEmailRequest(http.getRemoteAddr());
        emailVerificationService.resendLink(request.email().toLowerCase(Locale.ROOT));
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest http) {
        ipLimitService.countEmailRequest(http.getRemoteAddr());
        passwordResetService.requestLink(request.email().toLowerCase(Locale.ROOT));
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.reset(request.token(), request.newPassword());
    }
}

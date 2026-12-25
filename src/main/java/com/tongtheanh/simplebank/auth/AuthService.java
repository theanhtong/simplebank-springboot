package com.tongtheanh.simplebank.auth;

import com.tongtheanh.simplebank.auth.dto.AccessTokenResponse;
import com.tongtheanh.simplebank.auth.dto.ChangePasswordRequest;
import com.tongtheanh.simplebank.auth.dto.LoginRequest;
import com.tongtheanh.simplebank.auth.dto.LoginResponse;
import com.tongtheanh.simplebank.auth.dto.RegisterRequest;
import com.tongtheanh.simplebank.email.EmailJob;
import com.tongtheanh.simplebank.session.SessionService;
import com.tongtheanh.simplebank.user.User;
import com.tongtheanh.simplebank.user.UserRepository;
import com.tongtheanh.simplebank.user.UserResponse;
import jakarta.transaction.Transactional;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final SessionService sessionService;
    private final LoginAttemptService loginAttemptService;
    private final ApplicationEventPublisher events;

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = request.email().toLowerCase(Locale.ROOT);

        if (userRepository.existsByUsername(request.username())){
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists");
        }
        if (userRepository.existsByEmail(email)){
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already exists");
        }

        User user = new User(
                request.username(),
                passwordEncoder.encode(request.password()),
                request.fullName(),
                email);
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Username or email already exists", e);
        }
        // The bank account is created when the user verifies the email.
        events.publishEvent(new EmailJob(EmailJob.Type.VERIFY_EMAIL, user.getId()));

        return UserResponse.from(user);
    }

    public LoginResponse login(LoginRequest request, String userAgent, String clientIp) {
        loginAttemptService.countAttempt(request.username());
        User user = userRepository.findByUsername(request.username())
                .filter(u -> passwordEncoder.matches(request.password(), u.getHashedPassword()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid username or password"));
        loginAttemptService.reset(user.getUsername());
        if (!user.isEmailVerified()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Verify your email first");
        }
        return startSession(user, userAgent, clientIp);
    }

    // Ends every session, then starts a new one for the device that made the change.
    @Transactional
    public LoginResponse changePassword(
            Long userId, ChangePasswordRequest request, String userAgent, String clientIp) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        loginAttemptService.countAttempt(user.getUsername());
        if (!passwordEncoder.matches(request.currentPassword(), user.getHashedPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        loginAttemptService.reset(user.getUsername());

        user.changePassword(passwordEncoder.encode(request.newPassword()));
        sessionService.blockAll(userId);
        return startSession(user, userAgent, clientIp);
    }

    public AccessTokenResponse refresh(String refreshToken) {
        User user = sessionService.getUser(refreshToken);
        return new AccessTokenResponse(tokenService.createAccessToken(user));
    }

    public void logout(String refreshToken) {
        sessionService.block(refreshToken);
    }

    private LoginResponse startSession(User user, String userAgent, String clientIp) {
        String refreshToken = sessionService.create(user, userAgent, clientIp);
        return new LoginResponse(
                tokenService.createAccessToken(user), refreshToken, UserResponse.from(user));
    }
}

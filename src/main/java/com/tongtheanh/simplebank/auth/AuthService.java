package com.tongtheanh.simplebank.auth;

import com.tongtheanh.simplebank.account.Account;
import com.tongtheanh.simplebank.account.AccountRepository;
import com.tongtheanh.simplebank.auth.dto.LoginRequest;
import com.tongtheanh.simplebank.auth.dto.LoginResponse;
import com.tongtheanh.simplebank.auth.dto.RegisterRequest;
import com.tongtheanh.simplebank.user.User;
import com.tongtheanh.simplebank.user.UserRepository;
import com.tongtheanh.simplebank.user.UserResponse;
import jakarta.transaction.Transactional;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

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
        accountRepository.save(new Account(user));

        return UserResponse.from(user);
    }

    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.username())
                .filter(u -> passwordEncoder.matches(request.password(), u.getHashedPassword()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid username or password"));
        return new LoginResponse(tokenService.createAccessToken(user), UserResponse.from(user));
    }
}

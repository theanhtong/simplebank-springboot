package com.tongtheanh.simplebank.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.tongtheanh.simplebank.auth.dto.LoginRequest;
import com.tongtheanh.simplebank.auth.dto.RegisterRequest;
import com.tongtheanh.simplebank.support.IntegrationTest;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.server.ResponseStatusException;

class LoginLimitTests extends IntegrationTest {

    private static final String PASSWORD = "secret123";

    @Autowired
    private AuthService authService;
    @Autowired
    private StringRedisTemplate redis;

    @Test
    void locksAfterFiveWrongPasswords() {
        register("limit_lock");
        register("limit_other");

        failLogins("limit_lock", 5);

        assertThat(login("limit_lock", PASSWORD)).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(login("limit_other", PASSWORD)).isEqualTo(HttpStatus.OK);
    }

    @Test
    void successfulLoginResetsTheCount() {
        register("limit_reset");

        failLogins("limit_reset", 4);
        assertThat(login("limit_reset", PASSWORD)).isEqualTo(HttpStatus.OK);
        failLogins("limit_reset", 4);
        assertThat(login("limit_reset", PASSWORD)).isEqualTo(HttpStatus.OK);
    }

    @Test
    void lockExpiresAndIsNotExtendedByMoreAttempts() throws Exception {
        register("limit_expire");
        failLogins("limit_expire", 5);
        String key = "login_fail:limit_expire";
        assertThat(redis.getExpire(key)).isBetween(890L, 900L);

        redis.expire(key, Duration.ofSeconds(1));
        assertThat(login("limit_expire", PASSWORD)).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        Thread.sleep(1200);

        assertThat(login("limit_expire", PASSWORD)).isEqualTo(HttpStatus.OK);
    }

    @Test
    void unknownUsernamesAreLimitedToo() {
        failLogins("limit_unknown", 5);

        assertThat(login("limit_unknown", "wrong")).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void parallelGuessesCannotPassTheLimit() throws Exception {
        register("limit_race");
        Callable<?> guess = () -> authService.login(
                new LoginRequest("limit_race", "wrong-password"), null, null);

        List<Throwable> errors = runTogether(Collections.nCopies(20, guess));

        assertThat(errors).hasSize(20)
                .filteredOn(e -> ((ResponseStatusException) e).getStatusCode() == HttpStatus.UNAUTHORIZED)
                .hasSize(5);
    }

    private void register(String username) {
        authService.register(new RegisterRequest(
                username, PASSWORD, "Limit User", username + "@example.com"));
    }

    private void failLogins(String username, int times) {
        for (int i = 0; i < times; i++) {
            assertThat(login(username, "wrong-password")).isEqualTo(HttpStatus.UNAUTHORIZED);
        }
    }

    private HttpStatusCode login(String username, String password) {
        try {
            authService.login(new LoginRequest(username, password), null, null);
            return HttpStatus.OK;
        } catch (ResponseStatusException e) {
            return e.getStatusCode();
        }
    }
}

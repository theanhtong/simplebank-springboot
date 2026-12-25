package com.tongtheanh.simplebank.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.tongtheanh.simplebank.auth.dto.RegisterRequest;
import com.tongtheanh.simplebank.support.IntegrationTest;
import java.util.Collections;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class PasswordResetTests extends IntegrationTest {

    private static final String OLD = "secret123";
    private static final String NEW = "new-secret456";

    @Autowired
    private AuthService authService;
    @Autowired
    private PasswordResetService passwordResetService;

    @BeforeEach
    void emptyQueue() {
        runEmailWorker();
    }

    @Test
    void linkChangesThePasswordOnceAndEndsAllSessions() throws Exception {
        registerVerified("pwr_ok");
        String refreshToken = JsonPath.read(login("pwr_ok", OLD)
                .andReturn().getResponse().getContentAsString(), "$.refreshToken");

        String token = requestToken("pwr_ok");
        reset(token, NEW).andExpect(status().isNoContent());

        login("pwr_ok", OLD).andExpect(status().isUnauthorized());
        login("pwr_ok", NEW).andExpect(status().isOk());
        postJson("/auth/refresh", "{\"refreshToken\": \"" + refreshToken + "\"}")
                .andExpect(status().isUnauthorized());
        reset(token, "another-secret").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid or expired link"));
    }

    @Test
    void askingForALinkDoesNotChangeThePassword() throws Exception {
        registerVerified("pwr_wait");
        requestToken("pwr_wait");

        login("pwr_wait", OLD).andExpect(status().isOk());
    }

    @Test
    void unlocksAUserWithTooManyWrongPasswords() throws Exception {
        registerVerified("pwr_locked");
        for (int i = 0; i < 6; i++) {
            login("pwr_locked", "wrong-password");
        }
        login("pwr_locked", OLD).andExpect(status().isTooManyRequests());

        reset(requestToken("pwr_locked"), NEW).andExpect(status().isNoContent());

        login("pwr_locked", NEW).andExpect(status().isOk());
    }

    @Test
    void rejectsExpiredAndReplacedLinks() throws Exception {
        registerVerified("pwr_old");
        String replaced = requestToken("pwr_old");
        String expired = requestToken("pwr_old");
        jdbc.update("update password_resets set expires_at = now() - interval '1 second'");

        reset(replaced, NEW).andExpect(status().isBadRequest());
        reset(expired, NEW).andExpect(status().isBadRequest());
        login("pwr_old", OLD).andExpect(status().isOk());
    }

    @Test
    void invalidPasswordDoesNotUseUpTheLink() throws Exception {
        registerVerified("pwr_weak");
        String token = requestToken("pwr_weak");

        reset(token, "short").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.newPassword").exists());

        reset(token, NEW).andExpect(status().isNoContent());
    }

    @Test
    void doesNotRevealWhoIsRegistered() throws Exception {
        authService.register(new RegisterRequest("pwr_new", OLD, "Reset User", "pwr_new@example.com"));
        runEmailWorker();

        forgot("pwr_unknown@example.com").andExpect(status().isAccepted());
        forgot("pwr_new@example.com").andExpect(status().isAccepted());

        assertThat(emailQueueSize()).isZero();
    }

    @Test
    void limitsRequestsPerEmail() throws Exception {
        for (int i = 0; i < 5; i++) {
            forgot("pwr_limit@example.com").andExpect(status().isAccepted());
        }

        forgot("pwr_limit@example.com").andExpect(status().isTooManyRequests());
    }

    @Test
    void parallelRequestsUseTheLinkOnce() throws Exception {
        registerVerified("pwr_race");
        String token = requestToken("pwr_race");
        Callable<?> reset = () -> {
            passwordResetService.reset(token, NEW);
            return null;
        };

        assertThat(runTogether(Collections.nCopies(5, reset))).hasSize(4);
    }

    @Test
    void verificationTokenCannotResetThePassword() throws Exception {
        authService.register(new RegisterRequest("pwr_mix", OLD, "Reset User", "pwr_mix@example.com"));
        runEmailWorker();

        reset(emails.lastTokenTo("pwr_mix@example.com"), NEW).andExpect(status().isBadRequest());
    }

    @Test
    void resetPageIsPublic() throws Exception {
        mvc.perform(get("/reset-password.html")).andExpect(status().isOk());
    }

    private void registerVerified(String username) {
        authService.register(new RegisterRequest(
                username, OLD, "Reset User", username + "@example.com"));
        verifyEmailOf(username);
        runEmailWorker();
    }

    private String requestToken(String username) throws Exception {
        forgot(username + "@example.com").andExpect(status().isAccepted());
        runEmailWorker();
        return emails.lastTokenTo(username + "@example.com");
    }

    private ResultActions forgot(String email) throws Exception {
        return postJson("/auth/forgot-password", "{\"email\": \"" + email + "\"}");
    }

    private ResultActions reset(String token, String newPassword) throws Exception {
        return postJson("/auth/reset-password", """
                {"token": "%s", "newPassword": "%s"}""".formatted(token, newPassword));
    }

    private ResultActions login(String username, String password) throws Exception {
        return postJson("/auth/login", """
                {"username": "%s", "password": "%s"}""".formatted(username, password));
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}

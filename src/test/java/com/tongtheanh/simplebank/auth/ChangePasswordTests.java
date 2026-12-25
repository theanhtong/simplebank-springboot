package com.tongtheanh.simplebank.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.tongtheanh.simplebank.auth.dto.ChangePasswordRequest;
import com.tongtheanh.simplebank.auth.dto.LoginRequest;
import com.tongtheanh.simplebank.auth.dto.LoginResponse;
import com.tongtheanh.simplebank.auth.dto.RegisterRequest;
import com.tongtheanh.simplebank.support.IntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class ChangePasswordTests extends IntegrationTest {

    private static final String OLD = "secret123";
    private static final String NEW = "new-secret456";

    @Autowired
    private AuthService authService;

    @Test
    void oldPasswordStopsWorking() throws Exception {
        LoginResponse user = registerAndLogin("chg_ok");

        changePassword(user, OLD, NEW).andExpect(status().isOk());

        login("chg_ok", OLD).andExpect(status().isUnauthorized());
        login("chg_ok", NEW).andExpect(status().isOk());
    }

    @Test
    void logsOutOtherDevicesButNotThisOneOrOtherUsers() throws Exception {
        LoginResponse phone = registerAndLogin("chg_devices");
        LoginResponse laptop = authService.login(new LoginRequest("chg_devices", OLD), null, null);
        LoginResponse otherUser = registerAndLogin("chg_other_user");

        String body = changePassword(laptop, OLD, NEW).andReturn().getResponse().getContentAsString();

        refresh(phone.refreshToken()).andExpect(status().isUnauthorized());
        refresh(laptop.refreshToken()).andExpect(status().isUnauthorized());
        refresh(JsonPath.read(body, "$.refreshToken")).andExpect(status().isOk());
        refresh(otherUser.refreshToken()).andExpect(status().isOk());
    }

    @Test
    void wrongCurrentPasswordChangesNothing() throws Exception {
        LoginResponse user = registerAndLogin("chg_wrong");

        changePassword(user, "wrong-password", NEW).andExpect(status().isBadRequest());

        refresh(user.refreshToken()).andExpect(status().isOk());
        login("chg_wrong", OLD).andExpect(status().isOk());
    }

    @Test
    void wrongCurrentPasswordsAreLimited() throws Exception {
        LoginResponse user = registerAndLogin("chg_limit");
        for (int i = 0; i < 5; i++) {
            changePassword(user, "wrong-password", NEW).andExpect(status().isBadRequest());
        }

        changePassword(user, OLD, NEW).andExpect(status().isTooManyRequests());
    }

    @Test
    void rejectsInvalidNewPasswordAndMissingToken() throws Exception {
        LoginResponse user = registerAndLogin("chg_invalid");

        changePassword(user, OLD, "short").andExpect(status().isBadRequest());
        changePassword(user, OLD, "ế".repeat(25)).andExpect(status().isBadRequest());
        postJson("/auth/change-password", null, """
                {"currentPassword": "%s", "newPassword": "%s"}""".formatted(OLD, NEW))
                .andExpect(status().isUnauthorized());
        login("chg_invalid", OLD).andExpect(status().isOk());
    }

    @Test
    void onlyOneOfTwoParallelChangesWins() throws Exception {
        LoginResponse user = registerAndLogin("chg_race");
        Long userId = user.user().id();

        List<Throwable> errors = runTogether(List.of(
                () -> authService.changePassword(userId, new ChangePasswordRequest(OLD, NEW + "1"), null, null),
                () -> authService.changePassword(userId, new ChangePasswordRequest(OLD, NEW + "2"), null, null)));

        assertThat(errors).hasSize(1);
        Long activeSessions = jdbc.queryForObject(
                "select count(*) from sessions where user_id = ? and not is_blocked", Long.class, userId);
        assertThat(activeSessions).isEqualTo(1);
    }

    private LoginResponse registerAndLogin(String username) {
        authService.register(new RegisterRequest(
                username, OLD, "Change User", username + "@example.com"));
        verifyEmailOf(username);
        return authService.login(new LoginRequest(username, OLD), null, null);
    }

    private ResultActions changePassword(LoginResponse user, String current, String next) throws Exception {
        return postJson("/auth/change-password", user.accessToken(), """
                {"currentPassword": "%s", "newPassword": "%s"}""".formatted(current, next));
    }

    private ResultActions login(String username, String password) throws Exception {
        return postJson("/auth/login", null, """
                {"username": "%s", "password": "%s"}""".formatted(username, password));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return postJson("/auth/refresh", null, "{\"refreshToken\": \"" + refreshToken + "\"}");
    }

    private ResultActions postJson(String path, String token, String body) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON).content(body);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return mvc.perform(request);
    }
}

package com.tongtheanh.simplebank.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.tongtheanh.simplebank.auth.AuthService;
import com.tongtheanh.simplebank.auth.dto.RegisterRequest;
import com.tongtheanh.simplebank.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.test.web.servlet.ResultActions;

class SessionTests extends IntegrationTest {

    private static final String PASSWORD = "secret123";

    @Autowired
    private AuthService authService;
    @Autowired
    private SessionService sessionService;
    @Autowired
    private ScheduledTaskHolder scheduledTasks;

    @Test
    void refreshReturnsWorkingAccessToken() throws Exception {
        String refreshToken = registerAndLogin("ses_refresh");

        String accessToken = accessTokenFrom(refresh(refreshToken).andExpect(status().isOk()));

        getMe(accessToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ses_refresh"));
    }

    @Test
    void refreshUsesTheCurrentRole() throws Exception {
        String refreshToken = registerAndLogin("ses_role");
        Customer receiver = newCustomer(0);
        jdbc.update("update users set role = 'BANKER' where username = 'ses_role'");

        String accessToken = accessTokenFrom(refresh(refreshToken));

        mvc.perform(post("/accounts/{id}/deposit", receiver.accountId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": 100}"))
                .andExpect(status().isOk());
    }

    @Test
    void storesOnlyTheHashAndClientInfo() throws Exception {
        String refreshToken = registerAndLogin("ses_hash");

        var session = jdbc.queryForMap("""
                select s.* from sessions s join users u on u.id = s.user_id
                where u.username = 'ses_hash'""");

        assertThat(session.get("refresh_token_hash").toString()).hasSize(64).isNotEqualTo(refreshToken);
        assertThat(session.get("user_agent").toString()).hasSize(500);
        assertThat(session.get("client_ip")).isEqualTo("127.0.0.1");
    }

    @Test
    void logoutEndsOnlyThatSession() throws Exception {
        String laptop = registerAndLogin("ses_logout");
        String phone = login("ses_logout");

        logout(laptop).andExpect(status().isNoContent());

        refresh(laptop).andExpect(status().isUnauthorized());
        refresh(phone).andExpect(status().isOk());
    }

    @Test
    void logoutCanBeRepeated() throws Exception {
        String refreshToken = registerAndLogin("ses_repeat");

        logout(refreshToken).andExpect(status().isNoContent());
        logout(refreshToken).andExpect(status().isNoContent());
        logout("unknown-token").andExpect(status().isNoContent());
    }

    @Test
    void rejectsExpiredSession() throws Exception {
        String refreshToken = registerAndLogin("ses_expired");
        jdbc.update("""
                update sessions set expires_at = now() - interval '1 second'
                where user_id = (select id from users where username = 'ses_expired')""");

        refresh(refreshToken).andExpect(status().isUnauthorized());
    }

    @Test
    void cleanupDeletesOnlyExpiredSessions() throws Exception {
        registerAndLogin("ses_old");
        jdbc.update("""
                update sessions set expires_at = now() - interval '1 second'
                where user_id = (select id from users where username = 'ses_old')""");
        String active = login("ses_old");
        logout(login("ses_old"));

        assertThat(sessionService.deleteExpired()).isPositive();

        Long remaining = jdbc.queryForObject("""
                select count(*) from sessions s join users u on u.id = s.user_id
                where u.username = 'ses_old'""", Long.class);
        assertThat(remaining).isEqualTo(2);
        refresh(active).andExpect(status().isOk());
    }

    @Test
    void cleanupIsScheduled() {
        assertThat(scheduledTasks.getScheduledTasks())
                .anySatisfy(task -> assertThat(task.toString()).contains("SessionCleanupJob"));
    }

    @Test
    void rejectsInvalidRefreshToken() throws Exception {
        refresh("unknown-token").andExpect(status().isUnauthorized());
        refresh("").andExpect(status().isBadRequest());
    }

    @Test
    void refreshTokenIsNotAnAccessToken() throws Exception {
        getMe(registerAndLogin("ses_misuse")).andExpect(status().isUnauthorized());
    }

    private String registerAndLogin(String username) throws Exception {
        authService.register(new RegisterRequest(
                username, PASSWORD, "Session User", username + "@example.com"));
        verifyEmailOf(username);
        return login(username);
    }

    private String login(String username) throws Exception {
        String body = mvc.perform(post("/auth/login")
                        .header(HttpHeaders.USER_AGENT, "x".repeat(600))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"" + username + "\", \"password\": \"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.refreshToken");
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return postToken("/auth/refresh", refreshToken);
    }

    private ResultActions logout(String refreshToken) throws Exception {
        return postToken("/auth/logout", refreshToken);
    }

    private ResultActions postToken(String path, String refreshToken) throws Exception {
        return mvc.perform(post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\": \"" + refreshToken + "\"}"));
    }

    private ResultActions getMe(String token) throws Exception {
        return mvc.perform(get("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private String accessTokenFrom(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.accessToken");
    }
}

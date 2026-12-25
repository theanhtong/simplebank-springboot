package com.tongtheanh.simplebank.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tongtheanh.simplebank.auth.AuthService;
import com.tongtheanh.simplebank.auth.dto.LoginRequest;
import com.tongtheanh.simplebank.auth.dto.RegisterRequest;
import com.tongtheanh.simplebank.support.IntegrationTest;
import com.tongtheanh.simplebank.user.UnverifiedUserCleanupJob;
import java.util.Collections;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

class EmailVerificationTests extends IntegrationTest {

    private static final String PASSWORD = "secret123";

    @Autowired
    private AuthService authService;
    @Autowired
    private EmailVerificationService verificationService;
    @Autowired
    private UnverifiedUserCleanupJob cleanupJob;
    @Autowired
    private ScheduledTaskHolder scheduledTasks;
    @Autowired
    private TransactionTemplate transaction;

    // Other tests also register users and leave jobs behind.
    @BeforeEach
    void emptyQueue() {
        runEmailWorker();
    }

    @Test
    void cannotLoginOrReceiveMoneyBeforeVerifying() throws Exception {
        register("mail_ok");

        login("mail_ok", PASSWORD).andExpect(status().isForbidden());
        login("mail_ok", "wrong-password").andExpect(status().isUnauthorized());
        assertThat(accountsOf("mail_ok")).isZero();
        assertThat(jdbc.queryForObject("select count(*) from sessions where user_id = ?",
                Long.class, idOf("mail_ok"))).isZero();
    }

    @Test
    void linkCreatesTheAccountOnce() throws Exception {
        register("mail_link");
        runEmailWorker();
        String link = emails.lastTokenTo("mail_link@example.com");

        verify(link).andExpect(status().isOk());

        login("mail_link", PASSWORD).andExpect(status().isOk());
        mvc.perform(get("/accounts/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenOf("mail_link")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(0));
        verify(link).andExpect(status().isBadRequest());
        verify("unknown-token").andExpect(status().isBadRequest());
        assertThat(accountsOf("mail_link")).isEqualTo(1);
    }

    @Test
    void rejectsExpiredLink() throws Exception {
        register("mail_expired");
        runEmailWorker();
        jdbc.update("update email_verifications set expires_at = now() - interval '1 second' where user_id = ?",
                idOf("mail_expired"));

        verify(emails.lastTokenTo("mail_expired@example.com")).andExpect(status().isBadRequest());
    }

    @Test
    void storesOnlyTheHashOfTheToken() throws Exception {
        register("mail_hash");
        runEmailWorker();

        String stored = jdbc.queryForObject("select token_hash from email_verifications where user_id = ?",
                String.class, idOf("mail_hash"));

        assertThat(stored).hasSize(64).isNotEqualTo(emails.lastTokenTo("mail_hash@example.com"));
    }

    @Test
    void newLinkReplacesTheOldOne() throws Exception {
        register("mail_resend");
        runEmailWorker();
        String first = emails.lastTokenTo("mail_resend@example.com");

        resend("Mail_Resend@Example.com").andExpect(status().isAccepted());
        runEmailWorker();
        String second = emails.lastTokenTo("mail_resend@example.com");

        verify(first).andExpect(status().isBadRequest());
        verify(second).andExpect(status().isOk());
    }

    @Test
    void resendDoesNotRevealWhoIsRegistered() throws Exception {
        registerVerified("mail_known");

        resend("mail_known@example.com").andExpect(status().isAccepted());
        resend("mail_unknown@example.com").andExpect(status().isAccepted());

        assertThat(emailQueueSize()).isZero();
    }

    @Test
    void limitsEmailRequests() throws Exception {
        for (int i = 0; i < 5; i++) {
            resend("mail_limit@example.com").andExpect(status().isAccepted());
        }

        resend("mail_limit@example.com").andExpect(status().isTooManyRequests());
        resend("not-an-email").andExpect(status().isBadRequest());
    }

    @Test
    void cleanupDeletesOnlyOldUnverifiedUsers() throws Exception {
        registerVerified("old_verified");
        register("old_unverified");
        register("new_unverified");
        runEmailWorker();
        jdbc.update("update users set created_at = now() - interval '25 hours' where username like 'old_%'");

        cleanupJob.deleteUnverifiedUsers();

        assertThat(jdbc.queryForList("select username from users where username like '%\\_%verified'", String.class))
                .containsExactlyInAnyOrder("old_verified", "new_unverified");
        register("old_unverified");
    }

    @Test
    void parallelClicksUseTheLinkOnce() throws Exception {
        register("mail_race");
        runEmailWorker();
        String link = emails.lastTokenTo("mail_race@example.com");
        Callable<?> click = () -> {
            verificationService.verify(link);
            return null;
        };

        assertThat(runTogether(Collections.nCopies(10, click))).hasSize(9);
        assertThat(accountsOf("mail_race")).isEqualTo(1);
    }

    @Test
    void failedEmailIsSentAgain() throws Exception {
        String email = "mail_retry@example.com";
        emails.breakFor(email);
        register("mail_retry");
        runEmailWorker();
        assertThat(emails.sentTo(email)).isEmpty();

        emails.repairFor(email);
        Thread.sleep(150);
        emailWorker.poll();

        assertThat(emails.sentTo(email)).hasSize(1);
        assertThat(emailQueueSize()).isZero();
        verify(emails.lastTokenTo(email)).andExpect(status().isOk());
    }

    @Test
    void givesUpAfterFiveAttempts() throws Exception {
        emails.breakFor("mail_dead@example.com");
        register("mail_dead");
        for (int i = 0; i < 5; i++) {
            emailWorker.poll();
            assertThat(emailQueueSize()).isEqualTo(1);
            Thread.sleep(150);
        }

        emailWorker.poll();

        assertThat(emailQueueSize()).isZero();
    }

    @Test
    void rolledBackRegistrationSendsNoEmail() {
        transaction.executeWithoutResult(status -> {
            authService.register(new RegisterRequest(
                    "mail_undo", PASSWORD, "Mail User", "mail_undo@example.com"));
            status.setRollbackOnly();
        });

        assertThat(emailQueueSize()).isZero();
    }

    @Test
    void jobsAreScheduled() {
        assertThat(scheduledTasks.getScheduledTasks())
                .anySatisfy(task -> assertThat(task.toString()).contains("EmailWorker"))
                .anySatisfy(task -> assertThat(task.toString()).contains("UnverifiedUserCleanupJob"));
    }

    private void register(String username) {
        authService.register(new RegisterRequest(
                username, PASSWORD, "Mail User", username + "@example.com"));
    }

    private String registerVerified(String username) throws Exception {
        register(username);
        runEmailWorker();
        verify(emails.lastTokenTo(username + "@example.com")).andExpect(status().isOk());
        return tokenOf(username);
    }

    private String tokenOf(String username) {
        return authService.login(new LoginRequest(username, PASSWORD), null, null).accessToken();
    }

    private Long idOf(String username) {
        return jdbc.queryForObject("select id from users where username = ?", Long.class, username);
    }

    private Long accountsOf(String username) {
        return jdbc.queryForObject("select count(*) from accounts where user_id = ?", Long.class, idOf(username));
    }

    private ResultActions verify(String token) throws Exception {
        return mvc.perform(get("/auth/verify-email").param("token", token));
    }

    private ResultActions getMe(String username) throws Exception {
        return mvc.perform(get("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenOf(username)));
    }

    private ResultActions login(String username, String password) throws Exception {
        return postJson("/auth/login", null, """
                {"username": "%s", "password": "%s"}""".formatted(username, password));
    }

    private ResultActions resend(String email) throws Exception {
        return postJson("/auth/resend-verification", null, "{\"email\": \"" + email + "\"}");
    }

    private ResultActions postJson(String path, String token, String body) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON).content(body);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return mvc.perform(request);
    }
}

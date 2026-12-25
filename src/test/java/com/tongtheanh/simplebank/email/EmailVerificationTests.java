package com.tongtheanh.simplebank.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tongtheanh.simplebank.auth.AuthService;
import com.tongtheanh.simplebank.auth.dto.LoginRequest;
import com.tongtheanh.simplebank.auth.dto.RegisterRequest;
import com.tongtheanh.simplebank.support.FakeEmailSender;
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
    private EmailWorker worker;
    @Autowired
    private FakeEmailSender emails;
    @Autowired
    private ScheduledTaskHolder scheduledTasks;
    @Autowired
    private TransactionTemplate transaction;

    // Other tests also register users and leave jobs behind.
    @BeforeEach
    void emptyQueue() {
        runWorker();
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
        runWorker();
        String link = lastLinkTo("mail_link@example.com");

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
        runWorker();
        jdbc.update("update email_verifications set expires_at = now() - interval '1 second' where user_id = ?",
                idOf("mail_expired"));

        verify(lastLinkTo("mail_expired@example.com")).andExpect(status().isBadRequest());
    }

    @Test
    void storesOnlyTheHashOfTheToken() throws Exception {
        register("mail_hash");
        runWorker();

        String stored = jdbc.queryForObject("select token_hash from email_verifications where user_id = ?",
                String.class, idOf("mail_hash"));

        assertThat(stored).hasSize(64).isNotEqualTo(lastLinkTo("mail_hash@example.com"));
    }

    @Test
    void newLinkReplacesTheOldOne() throws Exception {
        register("mail_resend");
        runWorker();
        String first = lastLinkTo("mail_resend@example.com");

        resend("Mail_Resend@Example.com").andExpect(status().isAccepted());
        runWorker();
        String second = lastLinkTo("mail_resend@example.com");

        verify(first).andExpect(status().isBadRequest());
        verify(second).andExpect(status().isOk());
    }

    @Test
    void resendDoesNotRevealWhoIsRegistered() throws Exception {
        registerVerified("mail_known");

        resend("mail_known@example.com").andExpect(status().isAccepted());
        resend("mail_unknown@example.com").andExpect(status().isAccepted());

        assertThat(queueSize()).isZero();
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
        runWorker();
        jdbc.update("update users set created_at = now() - interval '25 hours' where username like 'old_%'");

        cleanupJob.deleteUnverifiedUsers();

        assertThat(jdbc.queryForList("select username from users where username like '%\\_%verified'", String.class))
                .containsExactlyInAnyOrder("old_verified", "new_unverified");
        register("old_unverified");
    }

    @Test
    void parallelClicksUseTheLinkOnce() throws Exception {
        register("mail_race");
        runWorker();
        String link = lastLinkTo("mail_race@example.com");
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
        runWorker();
        assertThat(emails.sentTo(email)).isEmpty();

        emails.repairFor(email);
        Thread.sleep(150);
        worker.poll();

        assertThat(emails.sentTo(email)).hasSize(1);
        assertThat(queueSize()).isZero();
        verify(lastLinkTo(email)).andExpect(status().isOk());
    }

    @Test
    void givesUpAfterFiveAttempts() throws Exception {
        emails.breakFor("mail_dead@example.com");
        register("mail_dead");
        for (int i = 0; i < 5; i++) {
            worker.poll();
            assertThat(queueSize()).isEqualTo(1);
            Thread.sleep(150);
        }

        worker.poll();

        assertThat(queueSize()).isZero();
    }

    @Test
    void rolledBackRegistrationSendsNoEmail() {
        transaction.executeWithoutResult(status -> {
            authService.register(new RegisterRequest(
                    "mail_undo", PASSWORD, "Mail User", "mail_undo@example.com"));
            status.setRollbackOnly();
        });

        assertThat(queueSize()).isZero();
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
        runWorker();
        verify(lastLinkTo(username + "@example.com")).andExpect(status().isOk());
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

    private void runWorker() {
        for (int i = 0; i < 20 && queueSize() > 0; i++) {
            worker.poll();
        }
    }

    private long queueSize() {
        Long size = redis.opsForStream().size(EmailQueue.STREAM);
        return size == null ? 0 : size;
    }

    private String lastLinkTo(String email) {
        String text = emails.sentTo(email).getLast().text();
        return text.replaceAll("(?s).*verify-email\\?token=(\\S+).*", "$1");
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

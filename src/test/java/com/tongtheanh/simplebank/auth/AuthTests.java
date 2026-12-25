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
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.server.ResponseStatusException;

class AuthTests extends IntegrationTest {

    private static final String PASSWORD = "secret123";

    @Autowired
    private AuthService authService;

    @Test
    void registerDoesNotCreateAnAccountYet() throws Exception {
        register("reg_ok", PASSWORD, "reg_ok@example.com")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("reg_ok"))
                .andExpect(jsonPath("$.hashedPassword").doesNotExist());

        Long accounts = jdbc.queryForObject("""
                select count(*) from accounts a join users u on u.id = a.user_id
                where u.username = 'reg_ok'""", Long.class);
        assertThat(accounts).isZero();
    }

    @ParameterizedTest
    @CsvSource({
            "ab, secret123, a@example.com",
            "UPPER, secret123, a@example.com",
            "bad_password, short, a@example.com",
            "bad_email, secret123, not-an-email"
    })
    void rejectsInvalidRegistration(String username, String password, String email) throws Exception {
        register(username, password, email).andExpect(status().isBadRequest());
    }

    // bcrypt counts bytes, not characters: each "ế" takes 3 bytes in UTF-8.
    @Test
    void limitsPasswordTo72Bytes() throws Exception {
        register("pw_72_bytes", "ế".repeat(24), "pw72@example.com").andExpect(status().isCreated());
        register("pw_75_bytes", "ế".repeat(25), "pw75@example.com").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsDuplicateUsername() throws Exception {
        register("dup_name", PASSWORD, "dup1@example.com").andExpect(status().isCreated());
        register("dup_name", PASSWORD, "dup2@example.com").andExpect(status().isConflict());
    }

    @Test
    void rejectsDuplicateEmailIgnoringCase() throws Exception {
        register("dup_email_1", PASSWORD, "Same@Example.com")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("same@example.com"));
        register("dup_email_2", PASSWORD, "same@example.com").andExpect(status().isConflict());
    }

    @Test
    void concurrentDuplicateRegistrationsReturnConflict() throws Exception {
        Callable<?> register = () -> authService.register(
                new RegisterRequest("race_user", PASSWORD, "Race User", "race@example.com"));

        List<Throwable> errors = runTogether(Collections.nCopies(10, register));

        assertThat(errors).hasSize(9).allSatisfy(error ->
                assertThat(error).isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT)));
    }

    @Test
    void loginReturnsWorkingToken() throws Exception {
        register("login_ok", PASSWORD, "login_ok@example.com").andExpect(status().isCreated());
        verifyEmailOf("login_ok");

        String body = login("login_ok", PASSWORD)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.accessToken");

        mvc.perform(get("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("login_ok"));
        mvc.perform(get("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer x" + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsWrongCredentials() throws Exception {
        register("login_bad", PASSWORD, "login_bad@example.com").andExpect(status().isCreated());
        verifyEmailOf("login_bad");

        login("login_bad", "wrong-password").andExpect(status().isUnauthorized());
        login("no_such_user", PASSWORD).andExpect(status().isUnauthorized());
    }

    private ResultActions register(String username, String password, String email) throws Exception {
        return postJson("/auth/register", """
                {"username": "%s", "password": "%s", "fullName": "Test User", "email": "%s"}"""
                .formatted(username, password, email));
    }

    private ResultActions login(String username, String password) throws Exception {
        return postJson("/auth/login", """
                {"username": "%s", "password": "%s"}""".formatted(username, password));
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}

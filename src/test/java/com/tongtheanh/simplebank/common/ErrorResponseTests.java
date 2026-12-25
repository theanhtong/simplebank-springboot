package com.tongtheanh.simplebank.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tongtheanh.simplebank.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class ErrorResponseTests extends IntegrationTest {

    @Test
    void namesEveryInvalidField() throws Exception {
        postJson("/auth/register", null, """
                {"username": "OK", "password": "short", "fullName": "Name", "email": "x"}""")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Some fields are invalid"))
                .andExpect(jsonPath("$.errors.length()").value(3))
                .andExpect(jsonPath("$.errors.username").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void namesThePasswordFieldWhenItHasTooManyBytes() throws Exception {
        postJson("/auth/register", null, """
                {"username": "too_long", "password": "%s", "fullName": "Name", "email": "a@example.com"}"""
                .formatted("ế".repeat(25)))
                .andExpect(jsonPath("$.errors.password[0]").value("must not exceed 72 bytes"));
    }

    @Test
    void namesInvalidQueryParameters() throws Exception {
        mvc.perform(get("/accounts/me/entries?size=101")
                        .header(HttpHeaders.AUTHORIZATION, bearer(newCustomer(0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.size").exists());
    }

    @Test
    void givesTheReason() throws Exception {
        postJson("/auth/login", null, "{\"username\": \"nobody_here\", \"password\": \"wrong\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid username or password"));
        postJson("/auth/login", null, "not json").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").exists());
    }

    @Test
    void securityErrorsUseTheSameFormat() throws Exception {
        String detail = "Missing, invalid or expired token";
        mvc.perform(get("/users/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(detail));
        mvc.perform(get("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer wrong"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(detail));

        Customer customer = newCustomer(0);
        postJson("/accounts/" + customer.accountId() + "/deposit", bearer(customer), "{\"amount\": 1}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("You are not allowed to do this"));
    }

    private ResultActions postJson(String path, String authorization, String body) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON).content(body);
        if (authorization != null) {
            request.header(HttpHeaders.AUTHORIZATION, authorization);
        }
        return mvc.perform(request);
    }
}

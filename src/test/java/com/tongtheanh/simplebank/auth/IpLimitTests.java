package com.tongtheanh.simplebank.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tongtheanh.simplebank.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class IpLimitTests extends IntegrationTest {

    private static final String SPAMMER = "203.0.113.1";
    private static final String OTHER = "203.0.113.2";

    @Test
    void limitsRegistrationsPerIp() throws Exception {
        for (int i = 0; i < 10; i++) {
            register("ip_user_" + i, SPAMMER).andExpect(status().isCreated());
        }

        register("ip_user_10", SPAMMER).andExpect(status().isTooManyRequests());
        assertThat(jdbc.queryForObject(
                "select count(*) from users where username = 'ip_user_10'", Long.class)).isZero();
        register("ip_user_10", OTHER).andExpect(status().isCreated());
    }

    @Test
    void limitsResendsPerIp() throws Exception {
        for (int i = 0; i < 20; i++) {
            resend("ip_resend_" + i, SPAMMER).andExpect(status().isAccepted());
        }

        resend("ip_resend_20", SPAMMER).andExpect(status().isTooManyRequests());
        resend("ip_resend_20", OTHER).andExpect(status().isAccepted());
    }

    private ResultActions register(String username, String ip) throws Exception {
        return postFrom(ip, "/auth/register", """
                {"username": "%s", "password": "secret123", "fullName": "Ip User", "email": "%s@example.com"}"""
                .formatted(username, username));
    }

    private ResultActions resend(String name, String ip) throws Exception {
        return postFrom(ip, "/auth/resend-verification", "{\"email\": \"" + name + "@example.com\"}");
    }

    private ResultActions postFrom(String ip, String path, String body) throws Exception {
        return mvc.perform(post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                }));
    }
}

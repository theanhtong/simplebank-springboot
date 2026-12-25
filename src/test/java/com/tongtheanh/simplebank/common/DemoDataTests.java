package com.tongtheanh.simplebank.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tongtheanh.simplebank.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("demo")
class DemoDataTests extends IntegrationTest {

    @Autowired
    private DemoData demoData;

    @ParameterizedTest
    @ValueSource(strings = {"alice", "bob", "carol", "david", "emma", "frank", "grace"})
    void demoUsersCanLogIn(String username) throws Exception {
        mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username": "%s", "password": "%s"}""".formatted(username, DemoData.PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void balancesMatchTheHistory() {
        assertThat(jdbc.queryForList("""
                select a.balance - coalesce(sum(e.amount), 0) from accounts a
                left join entries e on e.account_id = a.id group by a.id""", Long.class))
                .hasSizeGreaterThanOrEqualTo(7)
                .containsOnly(0L);
        assertThat(jdbc.queryForObject("select role from users where username = 'david'", String.class))
                .isEqualTo("BANKER");
    }

    @Test
    void startingAgainAddsNothing() {
        Long before = jdbc.queryForObject("select count(*) from entries", Long.class);

        demoData.run(null);

        assertThat(jdbc.queryForObject("select count(*) from entries", Long.class)).isEqualTo(before);
    }
}

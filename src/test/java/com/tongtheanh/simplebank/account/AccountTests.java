package com.tongtheanh.simplebank.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tongtheanh.simplebank.account.dto.DepositRequest;
import com.tongtheanh.simplebank.support.IntegrationTest;
import java.util.Collections;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class AccountTests extends IntegrationTest {

    @Test
    void returnsMyBalance() throws Exception {
        Customer customer = newCustomer(500);

        mvc.perform(get("/accounts/me").header(HttpHeaders.AUTHORIZATION, bearer(customer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(customer.accountId()))
                .andExpect(jsonPath("$.balance").value(500))
                .andExpect(jsonPath("$.currency").value("VND"));
    }

    @Test
    void requiresLogin() throws Exception {
        mvc.perform(get("/accounts/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void bankerCanDeposit() throws Exception {
        Customer customer = newCustomer(0);

        deposit(newBanker(), customer, "50000")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(50000));

        assertThat(entriesOf(customer)).containsExactly(50000L);
    }

    @Test
    void depositorCannotDeposit() throws Exception {
        Customer customer = newCustomer(0);

        deposit(customer, customer, "50000").andExpect(status().isForbidden());

        assertThat(balanceOf(customer)).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "1000000001", "null"})
    void rejectsInvalidDepositAmount(String amount) throws Exception {
        Customer customer = newCustomer(0);

        deposit(newBanker(), customer, amount).andExpect(status().isBadRequest());

        assertThat(balanceOf(customer)).isZero();
    }

    @Test
    void concurrentDepositsAreNotLost() throws Exception {
        Customer customer = newCustomer(0);
        Callable<?> deposit =
                () -> accountService.deposit(customer.accountId(), new DepositRequest(1000L));

        assertThat(runTogether(Collections.nCopies(50, deposit))).isEmpty();

        assertThat(balanceOf(customer)).isEqualTo(50_000);
        assertThat(entriesOf(customer)).hasSize(50);
    }

    private ResultActions deposit(Customer caller, Customer receiver, String amount) throws Exception {
        return mvc.perform(post("/accounts/{id}/deposit", receiver.accountId())
                .header(HttpHeaders.AUTHORIZATION, bearer(caller))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\": " + amount + "}"));
    }
}

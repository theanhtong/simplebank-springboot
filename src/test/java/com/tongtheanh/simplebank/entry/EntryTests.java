package com.tongtheanh.simplebank.entry;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tongtheanh.simplebank.account.dto.DepositRequest;
import com.tongtheanh.simplebank.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

class EntryTests extends IntegrationTest {

    @Test
    void returnsOnlyMyEntriesNewestFirst() throws Exception {
        Customer customer = newCustomer(1);
        newCustomer(999);
        accountService.deposit(customer.accountId(), new DepositRequest(2L));
        accountService.deposit(customer.accountId(), new DepositRequest(3L));

        getEntries(customer, "?page=0&size=2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].amount").value(3))
                .andExpect(jsonPath("$.items[1].amount").value(2))
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        getEntries(customer, "?page=1&size=2")
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].amount").value(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"?page=-1", "?size=0", "?size=101", "?page=abc"})
    void rejectsInvalidPaging(String query) throws Exception {
        getEntries(newCustomer(0), query).andExpect(status().isBadRequest());
    }

    @Test
    void requiresLogin() throws Exception {
        mvc.perform(get("/accounts/me/entries")).andExpect(status().isUnauthorized());
    }

    private ResultActions getEntries(Customer customer, String query) throws Exception {
        return mvc.perform(get("/accounts/me/entries" + query)
                .header(HttpHeaders.AUTHORIZATION, bearer(customer)));
    }
}

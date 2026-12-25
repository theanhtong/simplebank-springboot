package com.tongtheanh.simplebank.entry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tongtheanh.simplebank.account.dto.DepositRequest;
import com.tongtheanh.simplebank.support.IntegrationTest;
import com.tongtheanh.simplebank.transfer.TransferService;
import com.tongtheanh.simplebank.transfer.dto.TransferRequest;
import jakarta.persistence.EntityManagerFactory;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

class EntryTests extends IntegrationTest {

    @Autowired
    private TransferService transferService;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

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

    @Test
    void showsWhoIsOnTheOtherSide() throws Exception {
        Customer sender = newNamedCustomer("Nguyen Van An", 100);
        Customer receiver = newNamedCustomer("Tran Van Binh", 0);
        transfer(sender, receiver, 30);

        getEntries(sender, "")
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].amount").value(-30))
                .andExpect(jsonPath("$.items[0].counterparty.accountId").value(receiver.accountId()))
                .andExpect(jsonPath("$.items[0].counterparty.fullName").value("Tran Van Binh"))
                .andExpect(jsonPath("$.items[0].counterparty.length()").value(2))
                .andExpect(jsonPath("$.items[1].type").value("DEPOSIT"))
                .andExpect(jsonPath("$.items[1].counterparty").value(nullValue()));

        getEntries(receiver, "")
                .andExpect(jsonPath("$.items[0].amount").value(30))
                .andExpect(jsonPath("$.items[0].counterparty.accountId").value(sender.accountId()))
                .andExpect(jsonPath("$.items[0].counterparty.fullName").value("Nguyen Van An"));
    }

    @Test
    void loadsCounterpartiesWithoutExtraQueries() throws Exception {
        Customer receiver = newCustomer(0);
        for (int i = 0; i < 10; i++) {
            transfer(newCustomer(10), receiver, 10);
        }
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        getEntries(receiver, "?size=5").andExpect(jsonPath("$.items.length()").value(5));

        assertThat(statistics.getPrepareStatementCount()).isLessThan(5);
        statistics.setStatisticsEnabled(false);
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

    private Customer newNamedCustomer(String fullName, long balance) {
        Customer customer = newCustomer(balance);
        jdbc.update("update users set full_name = ? where id = ?", fullName, customer.userId());
        return customer;
    }

    private void transfer(Customer sender, Customer receiver, long amount) {
        transferService.transfer(
                sender.userId(), UUID.randomUUID(), new TransferRequest(receiver.accountId(), amount));
    }

    private ResultActions getEntries(Customer customer, String query) throws Exception {
        return mvc.perform(get("/accounts/me/entries" + query)
                .header(HttpHeaders.AUTHORIZATION, bearer(customer)));
    }
}

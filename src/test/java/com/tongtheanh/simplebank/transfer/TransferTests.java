package com.tongtheanh.simplebank.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.tongtheanh.simplebank.account.dto.DepositRequest;
import com.tongtheanh.simplebank.support.IntegrationTest;
import com.tongtheanh.simplebank.transfer.dto.TransferRequest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.server.ResponseStatusException;

class TransferTests extends IntegrationTest {

    @Autowired
    private TransferService transferService;

    @Test
    void movesMoneyAndRecordsBothEntries() throws Exception {
        Customer sender = newCustomer(100_000);
        Customer receiver = newCustomer(20_000);

        transfer(sender, receiver.accountId(), "30000")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fromAccountId").value(sender.accountId()))
                .andExpect(jsonPath("$.toAccountId").value(receiver.accountId()))
                .andExpect(jsonPath("$.balance").value(70_000));

        assertThat(balanceOf(sender)).isEqualTo(70_000);
        assertThat(balanceOf(receiver)).isEqualTo(50_000);
        assertThat(entriesOf(sender)).containsExactly(100_000L, -30_000L);
        assertThat(entriesOf(receiver)).containsExactly(20_000L, 30_000L);
    }

    // The sender has the higher id here, so the lock order differs from the money direction.
    @Test
    void movesMoneyFromHigherIdToLowerId() throws Exception {
        Customer receiver = newCustomer(0);
        Customer sender = newCustomer(500);

        transfer(sender, receiver.accountId(), "200").andExpect(status().isCreated());

        assertThat(balanceOf(sender)).isEqualTo(300);
        assertThat(balanceOf(receiver)).isEqualTo(200);
    }

    @Test
    void rejectsInsufficientBalance() throws Exception {
        Customer sender = newCustomer(100);
        Customer receiver = newCustomer(0);

        transfer(sender, receiver.accountId(), "101").andExpect(status().isConflict());

        assertThat(balanceOf(sender)).isEqualTo(100);
        assertThat(balanceOf(receiver)).isZero();
        assertThat(entriesOf(receiver)).isEmpty();
    }

    @Test
    void rejectsTransferToSelf() throws Exception {
        Customer sender = newCustomer(100);

        transfer(sender, sender.accountId(), "10").andExpect(status().isBadRequest());

        assertThat(balanceOf(sender)).isEqualTo(100);
    }

    @Test
    void rejectsUnknownReceiver() throws Exception {
        Customer sender = newCustomer(100);

        transfer(sender, 999_999L, "10").andExpect(status().isNotFound());

        assertThat(balanceOf(sender)).isEqualTo(100);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "1000000001", "null"})
    void rejectsInvalidAmount(String amount) throws Exception {
        Customer sender = newCustomer(100);
        Customer receiver = newCustomer(0);

        transfer(sender, receiver.accountId(), amount).andExpect(status().isBadRequest());

        assertThat(balanceOf(sender)).isEqualTo(100);
    }

    @Test
    void requiresLogin() throws Exception {
        mvc.perform(post("/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toAccountId\": 1, \"amount\": 1}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void concurrentTransfersCannotOverdraw() throws Exception {
        Customer sender = newCustomer(100);
        Customer receiver = newCustomer(0);
        Callable<?> transferAll = () -> transferService.transfer(
                sender.userId(), UUID.randomUUID(), new TransferRequest(receiver.accountId(), 100L));

        List<Throwable> errors = runTogether(Collections.nCopies(20, transferAll));

        assertThat(errors).hasSize(19).allSatisfy(error ->
                assertThat(error).isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT)));
        assertThat(balanceOf(sender)).isZero();
        assertThat(balanceOf(receiver)).isEqualTo(100);
    }

    @Test
    void concurrentTransfersInBothDirectionsDoNotDeadlock() throws Exception {
        Customer first = newCustomer(1_000_000);
        Customer second = newCustomer(1_000_000);
        List<Callable<?>> tasks = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            tasks.add(() -> transferService.transfer(
                    first.userId(), UUID.randomUUID(), new TransferRequest(second.accountId(), 1000L)));
            tasks.add(() -> transferService.transfer(
                    second.userId(), UUID.randomUUID(), new TransferRequest(first.accountId(), 700L)));
        }

        assertThat(runTogether(tasks)).isEmpty();

        assertThat(balanceOf(first)).isEqualTo(992_500);
        assertThat(balanceOf(second)).isEqualTo(1_007_500);
    }

    @Test
    void sameKeyMovesMoneyOnlyOnce() throws Exception {
        Customer sender = newCustomer(100);
        Customer receiver = newCustomer(0);
        String key = UUID.randomUUID().toString();

        String first = transfer(sender, key, receiver.accountId(), "100")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(first, "$.id");

        // The balance is now 0, but a retry still succeeds because no money moves.
        transfer(sender, key, receiver.accountId(), "100")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.balance").value(0));

        assertThat(balanceOf(sender)).isZero();
        assertThat(balanceOf(receiver)).isEqualTo(100);
        assertThat(entriesOf(receiver)).containsExactly(100L);
    }

    @Test
    void rejectsSameKeyForDifferentTransfer() throws Exception {
        Customer sender = newCustomer(100);
        Customer receiver = newCustomer(0);
        Customer other = newCustomer(0);
        String key = UUID.randomUUID().toString();
        transfer(sender, key, receiver.accountId(), "10").andExpect(status().isCreated());

        transfer(sender, key, receiver.accountId(), "20").andExpect(status().isConflict());
        transfer(sender, key, other.accountId(), "10").andExpect(status().isConflict());

        assertThat(balanceOf(sender)).isEqualTo(90);
    }

    @Test
    void differentSendersCanUseTheSameKey() throws Exception {
        Customer first = newCustomer(100);
        Customer second = newCustomer(100);
        Customer receiver = newCustomer(0);
        String key = UUID.randomUUID().toString();

        transfer(first, key, receiver.accountId(), "10").andExpect(status().isCreated());
        transfer(second, key, receiver.accountId(), "10").andExpect(status().isCreated());

        assertThat(balanceOf(receiver)).isEqualTo(20);
    }

    // A failed transfer is not stored, so the same key works after topping up.
    @Test
    void sameKeyCanBeRetriedAfterFailure() throws Exception {
        Customer sender = newCustomer(0);
        Customer receiver = newCustomer(0);
        String key = UUID.randomUUID().toString();
        transfer(sender, key, receiver.accountId(), "50").andExpect(status().isConflict());

        accountService.deposit(sender.accountId(), new DepositRequest(50L));

        transfer(sender, key, receiver.accountId(), "50").andExpect(status().isCreated());
        assertThat(balanceOf(receiver)).isEqualTo(50);
    }

    @Test
    void rejectsMissingOrInvalidKey() throws Exception {
        Customer sender = newCustomer(100);
        Customer receiver = newCustomer(0);

        transfer(sender, "not-a-uuid", receiver.accountId(), "10").andExpect(status().isBadRequest());
        mvc.perform(post("/transfers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sender))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toAccountId\": " + receiver.accountId() + ", \"amount\": 10}"))
                .andExpect(status().isBadRequest());

        assertThat(balanceOf(sender)).isEqualTo(100);
    }

    @Test
    void concurrentRequestsWithSameKeyMoveMoneyOnlyOnce() throws Exception {
        Customer sender = newCustomer(1000);
        Customer receiver = newCustomer(0);
        UUID key = UUID.randomUUID();
        Callable<?> transfer = () -> transferService.transfer(
                sender.userId(), key, new TransferRequest(receiver.accountId(), 100L));

        assertThat(runTogether(Collections.nCopies(20, transfer))).isEmpty();

        assertThat(balanceOf(sender)).isEqualTo(900);
        assertThat(balanceOf(receiver)).isEqualTo(100);
    }

    private ResultActions transfer(Customer sender, Long toAccountId, String amount) throws Exception {
        return transfer(sender, UUID.randomUUID().toString(), toAccountId, amount);
    }

    private ResultActions transfer(Customer sender, String key, Long toAccountId, String amount)
            throws Exception {
        return mvc.perform(post("/transfers")
                .header("Idempotency-Key", key)
                .header(HttpHeaders.AUTHORIZATION, bearer(sender))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"toAccountId\": " + toAccountId + ", \"amount\": " + amount + "}"));
    }
}

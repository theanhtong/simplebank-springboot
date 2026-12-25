package com.tongtheanh.simplebank.common;

import com.tongtheanh.simplebank.account.Account;
import com.tongtheanh.simplebank.account.AccountRepository;
import com.tongtheanh.simplebank.account.AccountService;
import com.tongtheanh.simplebank.account.dto.DepositRequest;
import com.tongtheanh.simplebank.transfer.TransferService;
import com.tongtheanh.simplebank.transfer.dto.TransferRequest;
import com.tongtheanh.simplebank.user.User;
import com.tongtheanh.simplebank.user.UserRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// The password is public, so never use the "demo" profile in production.
@Component
@Profile("demo")
@RequiredArgsConstructor
@Slf4j
public class DemoData implements ApplicationRunner {

    public static final String PASSWORD = "password123";

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final AccountService accountService;
    private final TransferService transferService;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbc;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByUsername("alice")) {
            log.info("Demo data already exists");
            return;
        }

        List<Account> customers = List.of(
                createCustomer("alice", "Alice Nguyen"),
                createCustomer("bob", "Bob Tran"),
                createCustomer("carol", "Carol Le"),
                createCustomer("emma", "Emma Hoang"),
                createCustomer("frank", "Frank Vo"),
                createCustomer("grace", "Grace Dang"));
        createBanker("david", "David Pham");

        for (int i = 0; i < customers.size(); i++) {
            deposit(customers.get(i), (i + 1) * 1_000_000);
        }

        // Everyone sends money to the next customer, enough to fill more than one page of history.
        for (int round = 1; round <= 5; round++) {
            for (int i = 0; i < customers.size(); i++) {
                Account from = customers.get(i);
                Account to = customers.get((i + 1) % customers.size());
                transfer(from, to, round * (i + 1) * 10_000);
            }
        }
        log.info("Demo data created");
    }

    private Account createCustomer(String username, String fullName) {
        User user = new User(username, passwordEncoder.encode(PASSWORD), fullName, username + "@example.com");
        user.verifyEmail();
        userRepository.save(user);
        return accountRepository.save(new Account(user));
    }

    private void createBanker(String username, String fullName) {
        Account account = createCustomer(username, fullName);
        jdbc.update("update users set role = 'BANKER' where id = ?", account.getUser().getId());
    }

    private void deposit(Account account, long amount) {
        accountService.deposit(account.getId(), new DepositRequest(amount));
    }

    private void transfer(Account from, Account to, long amount) {
        transferService.transfer(
                from.getUser().getId(), UUID.randomUUID(), new TransferRequest(to.getId(), amount));
    }
}

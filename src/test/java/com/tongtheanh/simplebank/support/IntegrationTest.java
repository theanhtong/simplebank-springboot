package com.tongtheanh.simplebank.support;

import com.tongtheanh.simplebank.account.Account;
import com.tongtheanh.simplebank.account.AccountRepository;
import com.tongtheanh.simplebank.account.AccountService;
import com.tongtheanh.simplebank.account.dto.DepositRequest;
import com.tongtheanh.simplebank.auth.TokenService;
import com.tongtheanh.simplebank.user.User;
import com.tongtheanh.simplebank.user.UserRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "app.jwt.secret=dGVzdC1vbmx5LXNlY3JldC1rZXktMzItYnl0ZXMhISE=")
@AutoConfigureMockMvc
@Import(ContainersTestConfig.class)
public abstract class IntegrationTest {

    private static final AtomicInteger COUNTER = new AtomicInteger();

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected AccountRepository accountRepository;
    @Autowired
    protected AccountService accountService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private TokenService tokenService;

    protected record Customer(Long userId, Long accountId) {
    }

    // Every test creates its own customers, so tests do not affect each other.
    protected Customer newCustomer(long balance) {
        String username = "user_" + COUNTER.incrementAndGet();
        User user = userRepository.save(
                new User(username, "not-a-real-hash", "Test User", username + "@example.com"));
        Account account = accountRepository.save(new Account(user));
        if (balance > 0) {
            accountService.deposit(account.getId(), new DepositRequest(balance));
        }
        return new Customer(user.getId(), account.getId());
    }

    protected Customer newBanker() {
        Customer banker = newCustomer(0);
        jdbc.update("update users set role = 'BANKER' where id = ?", banker.userId());
        return banker;
    }

    protected String bearer(Customer customer) {
        User user = userRepository.findById(customer.userId()).orElseThrow();
        return "Bearer " + tokenService.createAccessToken(user);
    }

    protected long balanceOf(Customer customer) {
        return accountRepository.findById(customer.accountId()).orElseThrow().getBalance();
    }

    protected List<Long> entriesOf(Customer customer) {
        return jdbc.queryForList(
                "select amount from entries where account_id = ? order by id",
                Long.class, customer.accountId());
    }

    // Runs all tasks at the same moment and returns the errors they threw.
    protected List<Throwable> runTogether(List<Callable<?>> tasks) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Throwable> errors = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(20)) {
            List<Future<?>> futures = new ArrayList<>();
            for (Callable<?> task : tasks) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                try {
                    future.get(60, TimeUnit.SECONDS);
                } catch (ExecutionException e) {
                    errors.add(e.getCause());
                }
            }
        }
        return errors;
    }
}

package com.tongtheanh.simplebank.account;

import com.tongtheanh.simplebank.account.dto.AccountResponse;
import com.tongtheanh.simplebank.account.dto.DepositRequest;
import com.tongtheanh.simplebank.entry.Entry;
import com.tongtheanh.simplebank.entry.EntryRepository;
import com.tongtheanh.simplebank.entry.EntryType;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;
    private final EntryRepository entryRepository;

    @Transactional(readOnly = true)
    public AccountResponse getMyAccount(Long userId) {
        return accountRepository.findByUserId(userId)
                .map(AccountResponse::from)
                .orElseThrow(AccountService::accountNotFound);
    }

    @Transactional
    public AccountResponse deposit(Long accountId, DepositRequest request) {
        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(AccountService::accountNotFound);

        account.deposit(request.amount());
        entryRepository.save(new Entry(account, EntryType.DEPOSIT, request.amount()));

        return AccountResponse.from(account);
    }

    private static ResponseStatusException accountNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
    }
}

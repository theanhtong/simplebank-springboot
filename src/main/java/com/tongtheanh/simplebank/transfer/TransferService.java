package com.tongtheanh.simplebank.transfer;

import com.tongtheanh.simplebank.account.Account;
import com.tongtheanh.simplebank.account.AccountRepository;
import com.tongtheanh.simplebank.entry.Entry;
import com.tongtheanh.simplebank.entry.EntryRepository;
import com.tongtheanh.simplebank.entry.EntryType;
import com.tongtheanh.simplebank.transfer.dto.TransferRequest;
import com.tongtheanh.simplebank.transfer.dto.TransferResponse;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class TransferService {

    private final AccountRepository accountRepository;
    private final EntryRepository entryRepository;
    private final TransferRepository transferRepository;

    @Transactional
    public TransferResponse transfer(Long userId, UUID idempotencyKey, TransferRequest request) {
        // Load only the id: an Account loaded before the lock would keep its old balance.
        Long fromId = accountRepository.findIdByUserId(userId)
                .orElseThrow(TransferService::accountNotFound);
        Long toId = request.toAccountId();
        long amount = request.amount();

        if (fromId.equals(toId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Cannot transfer to the same account");
        }

        // Always lock the lower id first to avoid deadlocks.
        Account first = lockAccount(Math.min(fromId, toId));
        Account second = lockAccount(Math.max(fromId, toId));
        Account from = first.getId().equals(fromId) ? first : second;
        Account to = first.getId().equals(fromId) ? second : first;

        // The sender's row is locked, so a duplicate request waits here and then sees the first one.
        Optional<Transfer> previous =
                transferRepository.findByFromAccountIdAndIdempotencyKey(fromId, idempotencyKey);
        if (previous.isPresent()) {
            return replay(previous.get(), toId, amount);
        }

        // Check the balance only after both rows are locked.
        if (from.getBalance() < amount) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient balance");
        }

        from.withdraw(amount);
        to.deposit(amount);

        Transfer transfer = transferRepository.save(new Transfer(from, to, amount, idempotencyKey));
        entryRepository.save(new Entry(from, EntryType.TRANSFER, -amount));
        entryRepository.save(new Entry(to, EntryType.TRANSFER, amount));

        return TransferResponse.from(transfer);
    }

    private static TransferResponse replay(Transfer previous, Long toId, long amount) {
        boolean sameRequest = previous.getToAccount().getId().equals(toId)
                && previous.getAmount() == amount;
        if (!sameRequest) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Idempotency key was already used for a different transfer");
        }
        return TransferResponse.from(previous);
    }

    private Account lockAccount(Long id) {
        return accountRepository.findByIdForUpdate(id)
                .orElseThrow(TransferService::accountNotFound);
    }

    private static ResponseStatusException accountNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
    }
}

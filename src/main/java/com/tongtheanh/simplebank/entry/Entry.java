package com.tongtheanh.simplebank.entry;

import com.tongtheanh.simplebank.account.Account;
import com.tongtheanh.simplebank.transfer.Transfer;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "entries")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Entry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id")
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transfer_id")
    private Transfer transfer;

    @Enumerated(EnumType.STRING)
    private EntryType type;

    private long amount;

    private Instant createdAt = Instant.now();

    private Entry(Account account, EntryType type, long amount, Transfer transfer) {
        this.account = account;
        this.type = type;
        this.amount = amount;
        this.transfer = transfer;
    }

    public static Entry deposit(Account account, long amount) {
        return new Entry(account, EntryType.DEPOSIT, amount, null);
    }

    public static Entry transferOut(Transfer transfer) {
        return new Entry(transfer.getFromAccount(), EntryType.TRANSFER, -transfer.getAmount(), transfer);
    }

    public static Entry transferIn(Transfer transfer) {
        return new Entry(transfer.getToAccount(), EntryType.TRANSFER, transfer.getAmount(), transfer);
    }

    // The account on the other side of the transfer, or null for a deposit.
    public Account getCounterparty() {
        if (transfer == null) {
            return null;
        }
        return amount < 0 ? transfer.getToAccount() : transfer.getFromAccount();
    }
}

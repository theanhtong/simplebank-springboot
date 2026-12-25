package com.tongtheanh.simplebank.entry;

import com.tongtheanh.simplebank.account.Account;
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

    @Enumerated(EnumType.STRING)
    private EntryType type;

    private long amount;

    private Instant createdAt = Instant.now();

    public Entry(Account account, EntryType type, long amount) {
        this.account = account;
        this.type = type;
        this.amount = amount;
    }
}

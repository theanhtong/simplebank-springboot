package com.tongtheanh.simplebank.entry.dto;

import com.tongtheanh.simplebank.account.Account;

public record CounterpartyResponse(Long accountId, String fullName) {

    public static CounterpartyResponse from(Account account) {
        return new CounterpartyResponse(account.getId(), account.getUser().getFullName());
    }
}

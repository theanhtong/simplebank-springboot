package com.tongtheanh.simplebank.account.dto;

import com.tongtheanh.simplebank.account.Account;

public record AccountResponse(Long id, long balance, String currency) {

    public static AccountResponse from(Account account) {
        return new AccountResponse(account.getId(), account.getBalance(), account.getCurrency());
    }
}

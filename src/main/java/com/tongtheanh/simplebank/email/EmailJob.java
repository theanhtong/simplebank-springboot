package com.tongtheanh.simplebank.email;

import java.util.Map;

// Asks the worker to send a verification link.
public record EmailJob(Long userId) {

    Map<String, String> toMap() {
        return Map.of("userId", userId.toString());
    }

    static EmailJob fromMap(Map<String, String> map) {
        return new EmailJob(Long.valueOf(map.get("userId")));
    }
}

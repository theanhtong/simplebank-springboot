package com.tongtheanh.simplebank.email;

import java.util.Map;

public record EmailJob(Type type, Long userId) {

    public enum Type {
        VERIFY_EMAIL,
        RESET_PASSWORD
    }

    Map<String, String> toMap() {
        return Map.of("type", type.name(), "userId", userId.toString());
    }

    static EmailJob fromMap(Map<String, String> map) {
        return new EmailJob(Type.valueOf(map.get("type")), Long.valueOf(map.get("userId")));
    }
}

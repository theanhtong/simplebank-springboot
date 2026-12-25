package com.tongtheanh.simplebank.user;

public record UserResponse(Long id, String username, String fullName, String email, boolean emailVerified) {
    public static UserResponse from (User user){
        return new UserResponse(user.getId(), user.getUsername(), user.getFullName(),
                user.getEmail(), user.isEmailVerified());
    }
}

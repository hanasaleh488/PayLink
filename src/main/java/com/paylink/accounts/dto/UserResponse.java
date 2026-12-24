package com.paylink.accounts.dto;

import java.time.Instant;

import com.paylink.accounts.User;

public record UserResponse(
        Long userId, String fullName, String email, String phone,
        String role, String verificationStatus, Instant createdAt
) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getUserId(), user.getFullName(), user.getEmail(), user.getPhone(),
                user.getRole().name(), user.getVerificationStatus().name(), user.getCreatedAt());
    }
}

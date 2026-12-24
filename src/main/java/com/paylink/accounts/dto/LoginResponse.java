package com.paylink.accounts.dto;

public record LoginResponse(Long userId, String fullName, String email, String role, String message, String token) {
}

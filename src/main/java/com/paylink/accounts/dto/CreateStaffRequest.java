package com.paylink.accounts.dto;

import com.paylink.accounts.UserRole;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Used by an admin to create agents, support staff and other admins. */
public record CreateStaffRequest(@NotNull UserRole role, @NotNull @Valid RegisterRequest account) {
}

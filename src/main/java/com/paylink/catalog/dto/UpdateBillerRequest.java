package com.paylink.catalog.dto;

import com.paylink.catalog.ActiveStatus;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateBillerRequest(@NotBlank @Size(max = 100) String name, @NotNull ActiveStatus status) {
}

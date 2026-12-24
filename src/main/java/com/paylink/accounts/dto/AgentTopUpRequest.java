package com.paylink.accounts.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AgentTopUpRequest(
        @NotBlank @Size(max = 150) String customerEmail,
        @NotNull @DecimalMin("1.00") @DecimalMax("50000.00") @Digits(integer = 17, fraction = 2) BigDecimal amount,
        @NotBlank @Size(max = 100) String idempotencyKey
) {
}

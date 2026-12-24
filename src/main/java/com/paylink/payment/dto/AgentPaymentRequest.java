package com.paylink.payment.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AgentPaymentRequest(
        @NotBlank @Size(max = 150) String customerEmail,
        @NotNull Long serviceId,
        @NotBlank @Size(max = 100) String billReference,
        @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
        @NotBlank @Size(max = 100) String idempotencyKey
) {
}

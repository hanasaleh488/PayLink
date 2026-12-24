package com.paylink.catalog.dto;

import java.math.BigDecimal;

import com.paylink.catalog.ActiveStatus;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body for creating and for editing a service. */
public record ServiceRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,29}") String serviceType,
        @NotBlank @Size(max = 100) String inputLabel,
        @NotBlank @Size(max = 200) String inputPattern,
        @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal minAmount,
        @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal maxAmount,
        @NotNull ActiveStatus status
) {
}

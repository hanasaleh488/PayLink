package com.paylink.fraud;

import java.math.BigDecimal;
import java.time.Instant;

import com.paylink.accounts.VerificationStatus;

/** The payment that is being checked. */
public record FraudContext(Long userId, VerificationStatus verificationStatus, BigDecimal amount, Instant now) {
}

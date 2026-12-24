package com.paylink.payment;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** A request to pay. agentId is null when the customer pays from the app. */
public record PaymentCommand(
        Long customerId, Long agentId, Long serviceId, String billReference, BigDecimal amount, String idempotencyKey
) {

    /** 350 becomes 350.00. More than two decimals is an error, never something to round away. */
    public PaymentCommand {
        amount = amount.setScale(2, RoundingMode.UNNECESSARY);
    }
}

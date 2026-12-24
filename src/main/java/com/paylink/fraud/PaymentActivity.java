package com.paylink.fraud;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * What the fraud rules need to know about earlier payments.
 * Payment Processing implements it, so this module does not depend on that one.
 */
public interface PaymentActivity {

    long countPaymentsSince(Long userId, Instant since);

    /** Sum of the bill amounts (without fees) of payments that were not rejected, failed or refunded. */
    BigDecimal totalPaidSince(Long userId, Instant since);
}

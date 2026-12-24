package com.paylink.payment;

/** The eight states of section 2.5 of the brief. */
public enum PaymentStatus {
    INITIATED,
    REJECTED,
    FUNDS_HELD,
    SENT_TO_BILLER,
    UNKNOWN,
    COMPLETED,
    FAILED,
    REFUNDED
}

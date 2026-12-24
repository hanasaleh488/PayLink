package com.paylink.payment.state;

/** What can happen to a payment. */
public enum PaymentEvent {
    CHECKS_PASSED,
    CHECKS_FAILED,
    REQUEST_SENT,
    BILLER_CONFIRMED,
    BILLER_REFUSED,
    BILLER_TIMED_OUT,
    HOLD_RELEASED
}

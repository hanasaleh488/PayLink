package com.paylink.payment.state;

import com.paylink.payment.PaymentStatus;

/** The payment exists but no money has moved yet. */
class InitiatedState extends PaymentState {

    @Override
    public PaymentStatus status() {
        return PaymentStatus.INITIATED;
    }

    @Override
    public PaymentStatus checksPassed() {
        return PaymentStatus.FUNDS_HELD;
    }

    @Override
    public PaymentStatus checksFailed() {
        return PaymentStatus.REJECTED;
    }
}

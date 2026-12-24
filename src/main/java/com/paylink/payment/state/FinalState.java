package com.paylink.payment.state;

import com.paylink.payment.PaymentStatus;

/** COMPLETED, REJECTED and REFUNDED: nothing can change any more. */
class FinalState extends PaymentState {

    private final PaymentStatus status;

    FinalState(PaymentStatus status) {
        this.status = status;
    }

    @Override
    public PaymentStatus status() {
        return status;
    }
}

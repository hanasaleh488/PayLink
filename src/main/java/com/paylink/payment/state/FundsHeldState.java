package com.paylink.payment.state;

import com.paylink.payment.PaymentStatus;

/** The money is reserved and the biller has not been called yet. */
class FundsHeldState extends PaymentState {

    @Override
    public PaymentStatus status() {
        return PaymentStatus.FUNDS_HELD;
    }

    @Override
    public PaymentStatus requestSent() {
        return PaymentStatus.SENT_TO_BILLER;
    }
}

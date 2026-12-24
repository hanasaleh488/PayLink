package com.paylink.payment.state;

import com.paylink.payment.PaymentStatus;

/** The biller did not take the payment. The only way on is to give the money back. */
class FailedState extends PaymentState {

    @Override
    public PaymentStatus status() {
        return PaymentStatus.FAILED;
    }

    @Override
    public PaymentStatus holdReleased() {
        return PaymentStatus.REFUNDED;
    }
}

package com.paylink.payment.state;

import com.paylink.payment.PaymentStatus;

/** Nobody knows yet whether the biller took the payment, so the money stays held. */
class UnknownState extends PaymentState {

    @Override
    public PaymentStatus status() {
        return PaymentStatus.UNKNOWN;
    }

    @Override
    public PaymentStatus billerConfirmed() {
        return PaymentStatus.COMPLETED;
    }

    @Override
    public PaymentStatus billerRefused() {
        return PaymentStatus.FAILED;
    }
}

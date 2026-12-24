package com.paylink.payment.state;

import com.paylink.payment.PaymentStatus;

/** The biller was called and the answer is still open. */
class SentToBillerState extends PaymentState {

    @Override
    public PaymentStatus status() {
        return PaymentStatus.SENT_TO_BILLER;
    }

    @Override
    public PaymentStatus billerConfirmed() {
        return PaymentStatus.COMPLETED;
    }

    @Override
    public PaymentStatus billerRefused() {
        return PaymentStatus.FAILED;
    }

    @Override
    public PaymentStatus billerTimedOut() {
        return PaymentStatus.UNKNOWN;
    }
}

package com.paylink.payment.state;

import com.paylink.payment.PaymentStatus;

public class IllegalPaymentTransitionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public IllegalPaymentTransitionException(PaymentStatus status, PaymentEvent event) {
        super("A payment in state " + status + " does not allow the event " + event);
    }
}

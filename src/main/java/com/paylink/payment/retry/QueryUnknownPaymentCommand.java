package com.paylink.payment.retry;

import com.paylink.common.RetryCommand;
import com.paylink.payment.PaymentService;

/** Asks the biller again what happened to an UNKNOWN payment. */
public record QueryUnknownPaymentCommand(PaymentService paymentService, Long paymentId) implements RetryCommand {

    @Override
    public void execute() {
        paymentService.queryUnknownPayment(paymentId);
    }

    @Override
    public String describe() {
        return "Re-query of payment " + paymentId;
    }
}

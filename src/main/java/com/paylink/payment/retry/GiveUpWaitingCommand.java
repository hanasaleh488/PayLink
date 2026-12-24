package com.paylink.payment.retry;

import com.paylink.common.RetryCommand;
import com.paylink.payment.PaymentService;

/** Moves a payment to UNKNOWN when the biller never answered or never called back. */
public record GiveUpWaitingCommand(PaymentService paymentService, Long paymentId) implements RetryCommand {

    @Override
    public void execute() {
        paymentService.giveUpWaiting(paymentId);
    }

    @Override
    public String describe() {
        return "Timeout of payment " + paymentId;
    }
}

package com.paylink.payment.retry;

import com.paylink.common.RetryCommand;
import com.paylink.payment.PaymentService;

/** Sends a payment whose money is held but that was never sent, because PayLink stopped in between. */
public record ResumeSubmissionCommand(PaymentService paymentService, Long paymentId) implements RetryCommand {

    @Override
    public void execute() {
        paymentService.submit(paymentId);
    }

    @Override
    public String describe() {
        return "Submission of payment " + paymentId;
    }
}

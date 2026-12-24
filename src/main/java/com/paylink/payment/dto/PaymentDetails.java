package com.paylink.payment.dto;

import java.time.Instant;
import java.util.List;

import com.paylink.payment.Payment;
import com.paylink.payment.PaymentAttempt;
import com.paylink.payment.PaymentStatusChange;

/** What support sees: the payment with its full history (FR-20). */
public record PaymentDetails(
        PaymentResponse payment, Long customerId, Long agentId, int queryCount, Instant nextQueryAt,
        List<PaymentStatusChange> history, List<PaymentAttempt> attempts
) {

    public static PaymentDetails from(Payment payment, List<PaymentStatusChange> history, List<PaymentAttempt> attempts) {
        return new PaymentDetails(PaymentResponse.from(payment), payment.getUserId(), payment.getAgentId(),
                payment.getQueryCount(), payment.getNextQueryAt(), history, attempts);
    }
}

package com.paylink.payment;

import java.math.BigDecimal;
import java.time.Instant;

import org.springframework.stereotype.Component;

import com.paylink.fraud.PaymentActivity;

/** Answers the questions of the fraud module about earlier payments. */
@Component
public class PaymentActivityAdapter implements PaymentActivity {

    private final PaymentRepository repository;

    public PaymentActivityAdapter(PaymentRepository repository) {
        this.repository = repository;
    }

    @Override
    public long countPaymentsSince(Long userId, Instant since) {
        return repository.countSince(userId, since);
    }

    @Override
    public BigDecimal totalPaidSince(Long userId, Instant since) {
        return repository.sumAmountSince(userId, since);
    }
}

package com.paylink.payment;

import java.time.Instant;

import com.paylink.integration.BillerOperationResult;
import com.paylink.integration.BillerOutcome;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Every answer from a biller, including duplicates that were ignored. */
@Entity
@Table(name = "payment_attempts")
public class PaymentAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long attemptId;

    @Column(nullable = false)
    private Long paymentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AttemptSource source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BillerOutcome outcome;

    @Column(length = 100)
    private String responseCode;

    @Column(length = 500)
    private String responseMessage;

    @Column(nullable = false)
    private Instant attemptedAt;

    protected PaymentAttempt() {
    }

    PaymentAttempt(Long paymentId, AttemptSource source, BillerOperationResult result, Instant now) {
        this.paymentId = paymentId;
        this.source = source;
        this.outcome = result.outcome();
        this.responseCode = shorten(result.code(), 100);
        this.responseMessage = shorten(result.message(), 500);
        this.attemptedAt = now;
    }

    private static String shorten(String text, int max) {
        return text != null && text.length() > max ? text.substring(0, max) : text;
    }

    public AttemptSource getSource() {
        return source;
    }

    public BillerOutcome getOutcome() {
        return outcome;
    }

    public String getResponseCode() {
        return responseCode;
    }

    public String getResponseMessage() {
        return responseMessage;
    }

    public Instant getAttemptedAt() {
        return attemptedAt;
    }
}

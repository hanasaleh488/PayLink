package com.paylink.payment;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One step in the history of a payment, shown to support (FR-20). */
@Entity
@Table(name = "payment_status_history")
public class PaymentStatusChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long historyId;

    @Column(nullable = false)
    private Long paymentId;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private PaymentStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus toStatus;

    @Column(length = 500)
    private String detail;

    @Column(nullable = false, length = 150)
    private String actor;

    @Column(nullable = false)
    private Instant createdAt;

    protected PaymentStatusChange() {
    }

    PaymentStatusChange(Long paymentId, PaymentStatus from, PaymentStatus to, String detail, String actor, Instant now) {
        this.paymentId = paymentId;
        this.fromStatus = from;
        this.toStatus = to;
        this.detail = detail != null && detail.length() > 500 ? detail.substring(0, 500) : detail;
        this.actor = actor;
        this.createdAt = now;
    }

    public PaymentStatus getFromStatus() {
        return fromStatus;
    }

    public PaymentStatus getToStatus() {
        return toStatus;
    }

    public String getDetail() {
        return detail;
    }

    public String getActor() {
        return actor;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

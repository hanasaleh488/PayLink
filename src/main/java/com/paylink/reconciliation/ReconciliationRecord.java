package com.paylink.reconciliation;

import java.math.BigDecimal;
import java.time.Instant;

import com.paylink.payment.Payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "reconciliation_records")
public class ReconciliationRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long reconciliationId;

    @Column(nullable = false)
    private Long settlementFileId;

    @Column(nullable = false, length = 100)
    private String paymentReference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ReconciliationResult result;

    @Column(nullable = false)
    private boolean needsReview;

    /** Status before reconciliation changed anything. */
    @Column(length = 20)
    private String paylinkStatus;

    @Column(precision = 19, scale = 2)
    private BigDecimal paylinkAmount;

    @Column(precision = 19, scale = 2)
    private BigDecimal billerAmount;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(nullable = false)
    private Instant createdAt;

    protected ReconciliationRecord() {
    }

    ReconciliationRecord(Long settlementFileId, String paymentReference, ReconciliationResult result,
                         Payment payment, BigDecimal billerAmount, String description, Instant now) {
        this.settlementFileId = settlementFileId;
        this.paymentReference = paymentReference;
        this.result = result;
        this.needsReview = result.needsReview();
        this.paylinkStatus = payment == null ? null : payment.getStatus().name();
        this.paylinkAmount = payment == null ? null : payment.getAmount();
        this.billerAmount = billerAmount;
        this.description = description;
        this.createdAt = now;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public ReconciliationResult getResult() {
        return result;
    }

    public boolean isNeedsReview() {
        return needsReview;
    }

    public String getPaylinkStatus() {
        return paylinkStatus;
    }

    public BigDecimal getPaylinkAmount() {
        return paylinkAmount;
    }

    public BigDecimal getBillerAmount() {
        return billerAmount;
    }

    public String getDescription() {
        return description;
    }
}

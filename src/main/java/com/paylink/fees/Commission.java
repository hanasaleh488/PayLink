package com.paylink.fees;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "commissions")
public class Commission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long commissionId;

    @Column(nullable = false, unique = true)
    private Long paymentId;

    @Column(nullable = false)
    private Long agentId;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal commissionRate;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal commissionAmount;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Commission() {
    }

    Commission(Long paymentId, Long agentId, BigDecimal rate, BigDecimal amount, Instant createdAt) {
        this.paymentId = paymentId;
        this.agentId = agentId;
        this.commissionRate = rate;
        this.commissionAmount = amount;
        this.createdAt = createdAt;
    }

    public Long getCommissionId() {
        return commissionId;
    }

    public Long getPaymentId() {
        return paymentId;
    }

    public Long getAgentId() {
        return agentId;
    }

    public BigDecimal getCommissionRate() {
        return commissionRate;
    }

    public BigDecimal getCommissionAmount() {
        return commissionAmount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

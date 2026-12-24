package com.paylink.fees;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * FIXED and PERCENTAGE services have one rule. A TIERED service has one rule per tier:
 * maxAmount is the upper end of the tier, and null means "everything above".
 */
@Entity
@Table(name = "fee_rules")
public class FeeRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long feeRuleId;

    @Column(nullable = false)
    private Long serviceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FeeType feeType;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal feeValue;

    @Column(precision = 19, scale = 2)
    private BigDecimal minFee;

    @Column(precision = 19, scale = 2)
    private BigDecimal maxAmount;

    protected FeeRule() {
    }

    public FeeRule(Long serviceId, FeeType feeType, BigDecimal feeValue, BigDecimal minFee, BigDecimal maxAmount) {
        this.serviceId = serviceId;
        this.feeType = feeType;
        this.feeValue = feeValue;
        this.minFee = minFee;
        this.maxAmount = maxAmount;
    }

    public Long getFeeRuleId() {
        return feeRuleId;
    }

    public Long getServiceId() {
        return serviceId;
    }

    public FeeType getFeeType() {
        return feeType;
    }

    public BigDecimal getFeeValue() {
        return feeValue;
    }

    public BigDecimal getMinFee() {
        return minFee;
    }

    public BigDecimal getMaxAmount() {
        return maxAmount;
    }
}

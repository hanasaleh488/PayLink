package com.paylink.fraud;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "fraud_blocks")
public class FraudBlock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long blockId;

    @Column(nullable = false, unique = true)
    private Long userId;

    /** Null means blocked until a support employee unblocks the account. */
    private Instant blockedUntil;

    @Column(nullable = false, length = 255)
    private String reason;

    @Column(nullable = false, length = 150)
    private String createdBy;

    @Column(nullable = false)
    private Instant createdAt;

    protected FraudBlock() {
    }

    FraudBlock(Long userId) {
        this.userId = userId;
    }

    void block(Instant until, String why, String by, Instant now) {
        this.blockedUntil = until;
        this.reason = why;
        this.createdBy = by;
        this.createdAt = now;
    }

    boolean isActive(Instant now) {
        return blockedUntil == null || blockedUntil.isAfter(now);
    }

    public Long getUserId() {
        return userId;
    }

    public Instant getBlockedUntil() {
        return blockedUntil;
    }

    public String getReason() {
        return reason;
    }

    public String getCreatedBy() {
        return createdBy;
    }
}

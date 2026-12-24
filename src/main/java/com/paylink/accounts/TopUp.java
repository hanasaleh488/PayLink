package com.paylink.accounts;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "topups")
public class TopUp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long topupId;

    @Column(nullable = false)
    private Long userId;

    private Long agentId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 20)
    private String method;

    @Column(nullable = false, length = 100)
    private String idempotencyKey;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected TopUp() {
    }

    TopUp(Long userId, Long agentId, BigDecimal amount, String method, String idempotencyKey, Instant createdAt) {
        this.userId = userId;
        this.agentId = agentId;
        this.amount = amount;
        this.method = method;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = createdAt;
    }

    boolean isSameRequest(Long otherAgentId, BigDecimal otherAmount) {
        return Objects.equals(agentId, otherAgentId) && amount.compareTo(otherAmount) == 0;
    }

    public Long getTopupId() {
        return topupId;
    }
}

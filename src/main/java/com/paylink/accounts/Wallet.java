package com.paylink.accounts;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A wallet belongs to a user, or to PayLink itself (systemCode is set).
 * It has no balance field: the balance is always the sum of its ledger entries.
 */
@Entity
@Table(name = "wallets")
public class Wallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long walletId;

    private Long userId;

    @Column(length = 30)
    private String systemCode;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Wallet() {
    }

    public Wallet(Long userId, Instant createdAt) {
        this.userId = userId;
        this.currency = "EGP";
        this.status = "ACTIVE";
        this.createdAt = createdAt;
    }

    public Long getWalletId() {
        return walletId;
    }

    public Long getUserId() {
        return userId;
    }

    public String getSystemCode() {
        return systemCode;
    }

    public String getCurrency() {
        return currency;
    }

    public String getStatus() {
        return status;
    }
}

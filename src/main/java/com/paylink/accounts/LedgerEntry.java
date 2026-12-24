package com.paylink.accounts;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One money movement in one wallet. Entries are only ever added, never changed. */
@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long entryId;

    @Column(nullable = false)
    private Long walletId;

    private Long paymentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private LedgerEntryType entryType;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal availableDelta;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal heldDelta;

    @Column(nullable = false, length = 300)
    private String description;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected LedgerEntry() {
    }

    LedgerEntry(Long walletId, Long paymentId, LedgerEntryType entryType,
                BigDecimal availableDelta, BigDecimal heldDelta, String description, Instant createdAt) {
        this.walletId = walletId;
        this.paymentId = paymentId;
        this.entryType = entryType;
        this.availableDelta = availableDelta;
        this.heldDelta = heldDelta;
        this.description = description;
        this.createdAt = createdAt;
    }

    public Long getEntryId() {
        return entryId;
    }

    public Long getWalletId() {
        return walletId;
    }

    public Long getPaymentId() {
        return paymentId;
    }

    public LedgerEntryType getEntryType() {
        return entryType;
    }

    public BigDecimal getAvailableDelta() {
        return availableDelta;
    }

    public BigDecimal getHeldDelta() {
        return heldDelta;
    }

    public String getDescription() {
        return description;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

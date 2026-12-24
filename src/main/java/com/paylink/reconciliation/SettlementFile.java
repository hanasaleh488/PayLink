package com.paylink.reconciliation;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "settlement_files")
public class SettlementFile {

    public enum Status {
        RECEIVED, PROCESSED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long settlementFileId;

    @Column(nullable = false, length = 30)
    private String billerCode;

    @Column(nullable = false)
    private LocalDate businessDate;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Column(nullable = false, length = 150)
    private String uploadedBy;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant processedAt;

    protected SettlementFile() {
    }

    SettlementFile(String billerCode, LocalDate businessDate, String content, String uploadedBy, Instant now) {
        this.billerCode = billerCode;
        this.businessDate = businessDate;
        this.content = content;
        this.uploadedBy = uploadedBy;
        this.status = Status.RECEIVED;
        this.createdAt = now;
    }

    void markProcessed(Instant now) {
        this.status = Status.PROCESSED;
        this.processedAt = now;
    }

    public Long getSettlementFileId() {
        return settlementFileId;
    }

    public String getBillerCode() {
        return billerCode;
    }

    public LocalDate getBusinessDate() {
        return businessDate;
    }

    public String getContent() {
        return content;
    }

    public Status getStatus() {
        return status;
    }

    public String getUploadedBy() {
        return uploadedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

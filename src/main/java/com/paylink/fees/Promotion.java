package com.paylink.fees;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Between the two dates (both included) the fee of this biller is zero. */
@Entity
@Table(name = "promotions")
public class Promotion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long promotionId;

    @Column(nullable = false)
    private Long billerId;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private LocalDate endDate;

    protected Promotion() {
    }

    public Promotion(Long billerId, LocalDate startDate, LocalDate endDate) {
        this.billerId = billerId;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    boolean covers(LocalDate day) {
        return !day.isBefore(startDate) && !day.isAfter(endDate);
    }

    boolean overlaps(LocalDate from, LocalDate to) {
        return !from.isAfter(endDate) && !to.isBefore(startDate);
    }

    public Long getPromotionId() {
        return promotionId;
    }

    public Long getBillerId() {
        return billerId;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }
}

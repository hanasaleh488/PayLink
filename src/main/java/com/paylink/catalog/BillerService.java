package com.paylink.catalog;

import java.math.BigDecimal;

import com.paylink.catalog.dto.ServiceRequest;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Something a customer can pay for, for example "Electricity bill" of ElectroCo. */
@Entity
@Table(name = "services")
public class BillerService {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long serviceId;

    @Column(nullable = false)
    private Long billerId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 30)
    private String serviceType;

    /** What the customer must type in, for example "Meter number". */
    @Column(nullable = false, length = 100)
    private String inputLabel;

    /** Regular expression that the typed value must match. */
    @Column(nullable = false, length = 200)
    private String inputPattern;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal minAmount;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal maxAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ActiveStatus status;

    protected BillerService() {
    }

    public BillerService(Long billerId, ServiceRequest request) {
        this.billerId = billerId;
        update(request);
    }

    public void update(ServiceRequest request) {
        this.name = request.name().trim();
        this.serviceType = request.serviceType();
        this.inputLabel = request.inputLabel().trim();
        this.inputPattern = request.inputPattern();
        this.minAmount = request.minAmount();
        this.maxAmount = request.maxAmount();
        this.status = request.status();
    }

    public Long getServiceId() {
        return serviceId;
    }

    public Long getBillerId() {
        return billerId;
    }

    public String getName() {
        return name;
    }

    public String getServiceType() {
        return serviceType;
    }

    public String getInputLabel() {
        return inputLabel;
    }

    public String getInputPattern() {
        return inputPattern;
    }

    public BigDecimal getMinAmount() {
        return minAmount;
    }

    public BigDecimal getMaxAmount() {
        return maxAmount;
    }

    public ActiveStatus getStatus() {
        return status;
    }
}

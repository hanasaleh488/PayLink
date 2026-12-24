package com.paylink.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

import com.paylink.payment.state.PaymentEvent;
import com.paylink.payment.state.PaymentState;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long paymentId;

    /** Sent to the biller and shown to the customer. */
    @Column(nullable = false, unique = true, length = 40)
    private String reference;

    /** The customer the bill belongs to. */
    @Column(nullable = false)
    private Long userId;

    /** The wallet that pays: the customer's own, or the agent's when the customer paid in cash. */
    @Column(nullable = false)
    private Long payerWalletId;

    private Long agentId;

    @Column(nullable = false)
    private Long billerId;

    @Column(nullable = false)
    private Long serviceId;

    @Column(nullable = false, length = 100)
    private String billReference;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal fee;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(nullable = false, length = 100)
    private String idempotencyKey;

    @Column(length = 100)
    private String billerReference;

    @Column(length = 500)
    private String failureReason;

    /** How many times an UNKNOWN payment was re-queried, and when to do it next. */
    @Column(nullable = false)
    private int queryCount;

    private Instant nextQueryAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected Payment() {
    }

    Payment(String reference, Long payerWalletId, Long billerId, BigDecimal fee, PaymentCommand command, Instant now) {
        this.reference = reference;
        this.userId = command.customerId();
        this.payerWalletId = payerWalletId;
        this.agentId = command.agentId();
        this.billerId = billerId;
        this.serviceId = command.serviceId();
        this.billReference = command.billReference();
        this.amount = command.amount();
        this.fee = fee;
        this.totalAmount = command.amount().add(fee);
        this.status = PaymentStatus.INITIATED;
        this.idempotencyKey = command.idempotencyKey();
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** The only way to change the status. The state decides whether the event is allowed. */
    void apply(PaymentEvent event, Instant now) {
        this.status = PaymentState.of(status).on(event);
        this.updatedAt = now;
        if (status != PaymentStatus.UNKNOWN) {
            this.nextQueryAt = null;
        }
    }

    void scheduleQuery(int alreadyDone, Instant nextAt) {
        this.queryCount = alreadyDone;
        this.nextQueryAt = nextAt;
    }

    void rememberBillerReference(String value) {
        if (value != null) {
            this.billerReference = value;
        }
    }

    void setFailureReason(String reason) {
        this.failureReason = reason.length() > 500 ? reason.substring(0, 500) : reason;
    }

    boolean isSameRequest(PaymentCommand command) {
        return serviceId.equals(command.serviceId())
                && billReference.equals(command.billReference())
                && amount.compareTo(command.amount()) == 0
                && Objects.equals(agentId, command.agentId());
    }

    public Long getPaymentId() {
        return paymentId;
    }

    public String getReference() {
        return reference;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getPayerWalletId() {
        return payerWalletId;
    }

    public Long getAgentId() {
        return agentId;
    }

    public Long getBillerId() {
        return billerId;
    }

    public Long getServiceId() {
        return serviceId;
    }

    public String getBillReference() {
        return billReference;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getFee() {
        return fee;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public String getBillerReference() {
        return billerReference;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public int getQueryCount() {
        return queryCount;
    }

    public Instant getNextQueryAt() {
        return nextQueryAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

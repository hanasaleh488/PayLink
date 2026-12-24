package com.paylink.payment.refund;

import java.time.Clock;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.paylink.accounts.WalletService;
import com.paylink.audit.AuditService;
import com.paylink.common.exception.ResourceNotFoundException;
import com.paylink.messaging.EventType;
import com.paylink.messaging.OutboxService;
import com.paylink.payment.Payment;
import com.paylink.payment.PaymentService;
import com.paylink.payment.PaymentStatus;
import com.paylink.payment.refund.RefundRequest.Status;

/**
 * Refund of a completed payment (FR-27). COMPLETED is a final state, so the payment keeps it:
 * the refund is a separate request with its own ledger entries.
 */
@Service
public class RefundService {

    private final RefundRequestRepository repository;
    private final PaymentService paymentService;
    private final WalletService walletService;
    private final OutboxService outbox;
    private final AuditService auditService;
    private final Clock clock;

    public RefundService(RefundRequestRepository repository, PaymentService paymentService,
                         WalletService walletService, OutboxService outbox, AuditService auditService, Clock clock) {
        this.repository = repository;
        this.paymentService = paymentService;
        this.walletService = walletService;
        this.outbox = outbox;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public RefundRequest request(Long userId, Long paymentId, String reason) {
        Payment payment = paymentService.getOwnPayment(userId, paymentId);
        if (payment.getStatus() != PaymentStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only completed payments can be refunded");
        }
        if (repository.findByPaymentId(paymentId).stream().anyMatch(other -> other.getStatus() != Status.REJECTED)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A refund was already requested for this payment");
        }
        return repository.save(new RefundRequest(paymentId, userId, reason, clock.instant()));
    }

    public List<RefundRequest> getPending() {
        return repository.findByStatusOrderByRefundRequestIdAsc(Status.PENDING);
    }

    @Transactional
    public RefundRequest approve(Long refundRequestId, String supportUser) {
        RefundRequest refund = lockPending(refundRequestId);
        Payment payment = paymentService.getById(refund.getPaymentId());

        walletService.refund(payment.getPayerWalletId(), payment.getPaymentId(),
                payment.getAmount(), payment.getFee(), refund.getReason(), supportUser);
        outbox.add(EventType.PAYMENT_REFUNDED, Map.of(
                "userId", String.valueOf(payment.getUserId()),
                "reference", payment.getReference(),
                "amount", payment.getAmount().toPlainString(),
                "total", payment.getTotalAmount().toPlainString()));
        return decide(refund, Status.APPROVED, supportUser);
    }

    @Transactional
    public RefundRequest reject(Long refundRequestId, String supportUser) {
        return decide(lockPending(refundRequestId), Status.REJECTED, supportUser);
    }

    private RefundRequest lockPending(Long refundRequestId) {
        RefundRequest refund = repository.findWithLockByRefundRequestId(refundRequestId)
                .orElseThrow(() -> new ResourceNotFoundException("Refund request not found"));
        if (refund.getStatus() != Status.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This request was already decided");
        }
        return refund;
    }

    private RefundRequest decide(RefundRequest refund, Status decision, String supportUser) {
        refund.decide(decision, supportUser, clock.instant());
        auditService.recordAction(supportUser, "REFUND_" + decision, "PAYMENT",
                String.valueOf(refund.getPaymentId()), refund.getReason());
        return repository.save(refund);
    }
}

package com.paylink.payment;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.paylink.catalog.BillerCatalogService;
import com.paylink.common.exception.ResourceNotFoundException;
import com.paylink.integration.BillerCallbackHandler;
import com.paylink.integration.BillerIntegrationService;
import com.paylink.integration.BillerOperationResult;
import com.paylink.payment.PaymentLifecycle.Submission;

/**
 * Public interface of Payment Processing. It puts the steps of section 2.2 in order:
 * short transaction, call to the biller without a transaction, short transaction.
 */
@Service
public class PaymentService implements BillerCallbackHandler {

    private final PaymentLifecycle lifecycle;
    private final PaymentRepository paymentRepository;
    private final PaymentStatusChangeRepository historyRepository;
    private final PaymentAttemptRepository attemptRepository;
    private final BillerIntegrationService billerIntegration;
    private final BillerCatalogService catalogService;

    public PaymentService(PaymentLifecycle lifecycle, PaymentRepository paymentRepository,
                          PaymentStatusChangeRepository historyRepository, PaymentAttemptRepository attemptRepository,
                          BillerIntegrationService billerIntegration, BillerCatalogService catalogService) {
        this.lifecycle = lifecycle;
        this.paymentRepository = paymentRepository;
        this.historyRepository = historyRepository;
        this.attemptRepository = attemptRepository;
        this.billerIntegration = billerIntegration;
        this.catalogService = catalogService;
    }

    // ---------- Paying ----------

    public Payment pay(PaymentCommand command) {
        requireAdapter(command.serviceId());
        Payment payment = lifecycle.initiate(command);
        submit(payment.getPaymentId());
        return getById(payment.getPaymentId());
    }

    /** Does nothing unless the money is held and the request was not sent yet, so repeating it is safe. */
    public void submit(Long paymentId) {
        Optional<Submission> submission = lifecycle.beginSubmission(paymentId);
        submission.ifPresent(ready -> {
            BillerOperationResult result = billerIntegration.payBill(ready.billerCode(), ready.request());
            lifecycle.applyResult(paymentId, result, AttemptSource.SUBMIT);
        });
    }

    /** Asks the biller about one UNKNOWN payment, if a re-query is due. */
    public void queryUnknownPayment(Long paymentId) {
        lifecycle.beginQuery(paymentId).ifPresent(query -> {
            BillerOperationResult result = billerIntegration.queryPayment(
                    query.billerCode(), query.request().paymentReference());
            lifecycle.applyResult(paymentId, result, AttemptSource.QUERY);
        });
    }

    /** For payments whose answer never came: PayLink crashed, or TopUpNet did not call back. */
    public void giveUpWaiting(Long paymentId) {
        lifecycle.applyResult(paymentId,
                BillerOperationResult.unknown("NO_ANSWER", "The biller did not answer in time"), AttemptSource.WATCHDOG);
    }

    @Override
    public boolean handleCallback(String billerCode, String paymentReference, BillerOperationResult result) {
        Payment payment = paymentRepository.findByReference(paymentReference)
                .filter(found -> found.getBillerId().equals(catalogService.getBillerByCode(billerCode).getBillerId()))
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        return lifecycle.applyResult(payment.getPaymentId(), result, AttemptSource.CALLBACK);
    }

    /** Used by reconciliation to close a payment that is still UNKNOWN. */
    public boolean resolveFromSettlement(Long paymentId, BillerOperationResult result) {
        return lifecycle.applyResult(paymentId, result, AttemptSource.SETTLEMENT);
    }

    private void requireAdapter(Long serviceId) {
        String billerCode = catalogService.getBillerById(
                catalogService.getServiceById(serviceId).getBillerId()).getCode();
        if (!billerIntegration.supports(billerCode)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This biller is not connected yet");
        }
    }

    // ---------- Reading ----------

    public Payment getById(Long paymentId) {
        return paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
    }

    /** A customer gets "not found" for somebody else's payment, not "forbidden". */
    public Payment getOwnPayment(Long userId, Long paymentId) {
        return paymentRepository.findByPaymentIdAndUserId(paymentId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
    }

    public List<Payment> getPaymentsOf(Long userId) {
        return paymentRepository.findTop100ByUserIdOrderByPaymentIdDesc(userId);
    }

    public Optional<Payment> findByReference(String reference) {
        return paymentRepository.findByReference(reference);
    }

    public List<PaymentStatusChange> getHistory(Long paymentId) {
        return historyRepository.findByPaymentIdOrderByHistoryIdAsc(paymentId);
    }

    public List<PaymentAttempt> getAttempts(Long paymentId) {
        return attemptRepository.findByPaymentIdOrderByAttemptIdAsc(paymentId);
    }

    public List<Payment> findByBiller(Long billerId, Collection<PaymentStatus> statuses, Instant from, Instant to) {
        return paymentRepository.findByBillerIdAndStatusInAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                billerId, statuses, from, to);
    }
}

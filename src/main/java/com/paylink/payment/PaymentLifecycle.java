package com.paylink.payment;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.paylink.accounts.User;
import com.paylink.accounts.UserService;
import com.paylink.accounts.Wallet;
import com.paylink.accounts.WalletService;
import com.paylink.audit.AuditService;
import com.paylink.catalog.BillerCatalogService;
import com.paylink.catalog.PayableService;
import com.paylink.common.exception.ResourceNotFoundException;
import com.paylink.fees.CommissionService;
import com.paylink.fees.FeeCalculationService;
import com.paylink.fraud.FraudCheckService;
import com.paylink.fraud.FraudContext;
import com.paylink.integration.BillerOperationResult;
import com.paylink.integration.BillerPaymentRequest;
import com.paylink.messaging.EventType;
import com.paylink.messaging.OutboxService;
import com.paylink.payment.state.PaymentEvent;
import com.paylink.settings.SettingKey;
import com.paylink.settings.SettingsService;

/**
 * The database steps of a payment. Every public method is one short transaction and none of
 * them calls a biller: waiting 10 seconds for a biller must not keep a database lock open.
 * PaymentService calls these steps in the right order.
 */
@Component
public class PaymentLifecycle {

    /** A payment that is ready to be sent, and to whom. */
    public record Submission(String billerCode, BillerPaymentRequest request) {
    }

    private final PaymentRepository paymentRepository;
    private final PaymentStatusChangeRepository historyRepository;
    private final PaymentAttemptRepository attemptRepository;
    private final BillerCatalogService catalogService;
    private final UserService userService;
    private final WalletService walletService;
    private final FeeCalculationService feeService;
    private final CommissionService commissionService;
    private final FraudCheckService fraudCheckService;
    private final SettingsService settings;
    private final OutboxService outbox;
    private final AuditService auditService;
    private final Clock clock;

    public PaymentLifecycle(PaymentRepository paymentRepository, PaymentStatusChangeRepository historyRepository,
                            PaymentAttemptRepository attemptRepository, BillerCatalogService catalogService,
                            UserService userService, WalletService walletService, FeeCalculationService feeService,
                            CommissionService commissionService, FraudCheckService fraudCheckService,
                            SettingsService settings, OutboxService outbox, AuditService auditService, Clock clock) {
        this.paymentRepository = paymentRepository;
        this.historyRepository = historyRepository;
        this.attemptRepository = attemptRepository;
        this.catalogService = catalogService;
        this.userService = userService;
        this.walletService = walletService;
        this.feeService = feeService;
        this.commissionService = commissionService;
        this.fraudCheckService = fraudCheckService;
        this.settings = settings;
        this.outbox = outbox;
        this.auditService = auditService;
        this.clock = clock;
    }

    // ---------- Step 1: check and hold ----------

    /** Creates the payment, or returns the first one when the idempotency key was used before. */
    @Transactional
    public Payment initiate(PaymentCommand command) {
        // Both locks are held until commit. Customer first, then agent: always the same order.
        Wallet customerWallet = walletService.lockWallet(command.customerId());

        Optional<Payment> earlier = paymentRepository.findByUserIdAndIdempotencyKey(
                command.customerId(), command.idempotencyKey());
        if (earlier.isPresent()) {
            if (!earlier.get().isSameRequest(command)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Idempotency key was already used for a different request");
            }
            return earlier.get();
        }

        Wallet payerWallet = command.agentId() == null ? customerWallet : walletService.lockWallet(command.agentId());
        PayableService service = catalogService.getPayableService(command.serviceId(), command.billReference());
        BigDecimal fee = feeService.calculateFee(service.billerId(), service.serviceId(), command.amount());
        Instant now = clock.instant();
        String actor = actorOf(command);

        // The checks come before the insert, so a rule that counts payments does not count this one.
        Optional<String> objection = findObjection(command, service, now);

        Payment payment = paymentRepository.save(new Payment(
                newReference(), payerWallet.getWalletId(), service.billerId(), fee, command, now));
        recordHistory(payment, null, "Payment created", actor);

        if (objection.isEmpty()
                && !walletService.hold(payerWallet.getWalletId(), payment.getPaymentId(), payment.getTotalAmount(), actor)) {
            objection = Optional.of("The wallet balance is too low for " + payment.getTotalAmount() + " EGP");
        }

        if (objection.isPresent()) {
            payment.setFailureReason(objection.get());
            change(payment, PaymentEvent.CHECKS_FAILED, objection.get(), actor);
        } else {
            change(payment, PaymentEvent.CHECKS_PASSED, "Money held", actor);
        }
        return paymentRepository.save(payment);
    }

    private Optional<String> findObjection(PaymentCommand command, PayableService service, Instant now) {
        User customer = userService.getById(command.customerId());
        Optional<String> reason = fraudCheckService.findReasonToReject(new FraudContext(
                customer.getUserId(), customer.getVerificationStatus(), command.amount(), now));
        if (reason.isPresent()) {
            return reason;
        }
        if (command.amount().compareTo(service.minAmount()) < 0 || command.amount().compareTo(service.maxAmount()) > 0) {
            return Optional.of(service.serviceName() + " accepts amounts from "
                    + service.minAmount() + " to " + service.maxAmount() + " EGP");
        }
        return Optional.empty();
    }

    // ---------- Step 2: mark as sent ----------

    /** Only the caller that moves the payment to SENT_TO_BILLER gets the request, so it is sent once. */
    @Transactional
    public Optional<Submission> beginSubmission(Long paymentId) {
        Payment payment = lock(paymentId);
        if (payment.getStatus() != PaymentStatus.FUNDS_HELD) {
            return Optional.empty();
        }
        change(payment, PaymentEvent.REQUEST_SENT, "Request sent to the biller", "system");
        paymentRepository.save(payment);
        return Optional.of(new Submission(
                catalogService.getBillerById(payment.getBillerId()).getCode(),
                new BillerPaymentRequest(payment.getReference(), payment.getBillReference(), payment.getAmount())));
    }

    // ---------- Step 3: use the answer ----------

    /**
     * Applies an answer from any source: direct reply, re-query, callback or settlement file.
     * Returns false when it changed nothing, for example for a second callback.
     */
    @Transactional
    public boolean applyResult(Long paymentId, BillerOperationResult result, AttemptSource source) {
        Payment payment = lock(paymentId);
        attemptRepository.save(new PaymentAttempt(paymentId, source, result, clock.instant()));

        PaymentStatus status = payment.getStatus();
        boolean open = status == PaymentStatus.SENT_TO_BILLER || status == PaymentStatus.UNKNOWN;
        String actor = "biller-" + source.name().toLowerCase(Locale.ROOT);

        if (!open) {
            auditIgnoredAnswer(payment, result, actor);
            return false;
        }

        switch (result.outcome()) {
            case CONFIRMED -> complete(payment, result, actor);
            case REFUSED -> failAndRefund(payment, result, actor);
            case UNKNOWN, NOT_FOUND -> {
                if (status == PaymentStatus.UNKNOWN) {
                    return false;
                }
                becomeUnknown(payment, result.message(), actor);
            }
            case ACCEPTED -> {
                payment.rememberBillerReference(result.billerReference());
                paymentRepository.save(payment);
                return false;
            }
        }
        paymentRepository.save(payment);
        return true;
    }

    private void complete(Payment payment, BillerOperationResult result, String actor) {
        change(payment, PaymentEvent.BILLER_CONFIRMED, result.message(), actor);
        payment.rememberBillerReference(result.billerReference());
        walletService.capture(payment.getPayerWalletId(), payment.getPaymentId(),
                payment.getAmount(), payment.getFee(), actor);
        if (payment.getAgentId() != null) {
            commissionService.creditAgent(payment.getPaymentId(), payment.getAgentId(), payment.getFee(), actor);
        }
        publish(payment, EventType.PAYMENT_COMPLETED);
    }

    private void failAndRefund(Payment payment, BillerOperationResult result, String actor) {
        payment.setFailureReason(result.message());
        change(payment, PaymentEvent.BILLER_REFUSED, result.message(), actor);
        walletService.release(payment.getPayerWalletId(), payment.getPaymentId(),
                payment.getTotalAmount(), result.message(), actor);
        change(payment, PaymentEvent.HOLD_RELEASED, "Held money returned to the wallet", actor);
        publish(payment, EventType.PAYMENT_FAILED);
    }

    /** The money stays held: it is only returned once we are sure the biller did not receive it. */
    private void becomeUnknown(Payment payment, String detail, String actor) {
        change(payment, PaymentEvent.BILLER_TIMED_OUT, detail, actor);
        List<Duration> delays = settings.getMinutesList(SettingKey.PAYMENT_RETRY_DELAYS);
        payment.scheduleQuery(0, clock.instant().plus(delays.get(0)));
        publish(payment, EventType.PAYMENT_PROCESSING);
    }

    /** A repeated answer is normal. A contradicting answer needs a person, so it is marked clearly. */
    private void auditIgnoredAnswer(Payment payment, BillerOperationResult result, String actor) {
        boolean contradiction = switch (result.outcome()) {
            case CONFIRMED -> payment.getStatus() != PaymentStatus.COMPLETED;
            case REFUSED -> payment.getStatus() == PaymentStatus.COMPLETED;
            default -> false;
        };
        auditService.recordAction(actor, contradiction ? "CONTRADICTING_ANSWER" : "DUPLICATE_ANSWER_IGNORED",
                "PAYMENT", payment.getReference(),
                "Biller said " + result.outcome() + " but the payment is already " + payment.getStatus());
    }

    // ---------- Re-query of UNKNOWN payments ----------

    /** Reserves one re-query and schedules the next. Returns empty when nothing has to be done. */
    @Transactional
    public Optional<Submission> beginQuery(Long paymentId) {
        Payment payment = lock(paymentId);
        Instant now = clock.instant();
        if (payment.getStatus() != PaymentStatus.UNKNOWN
                || payment.getNextQueryAt() == null || payment.getNextQueryAt().isAfter(now)) {
            return Optional.empty();
        }
        List<Duration> delays = settings.getMinutesList(SettingKey.PAYMENT_RETRY_DELAYS);
        int done = payment.getQueryCount() + 1;
        // After the last re-query the payment waits for the settlement file.
        payment.scheduleQuery(done, done < delays.size() ? now.plus(delays.get(done)) : null);
        paymentRepository.save(payment);
        return Optional.of(new Submission(
                catalogService.getBillerById(payment.getBillerId()).getCode(),
                new BillerPaymentRequest(payment.getReference(), payment.getBillReference(), payment.getAmount())));
    }

    // ---------- Helpers ----------

    private Payment lock(Long paymentId) {
        return paymentRepository.findWithLockByPaymentId(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
    }

    private void change(Payment payment, PaymentEvent event, String detail, String actor) {
        PaymentStatus from = payment.getStatus();
        payment.apply(event, clock.instant());
        recordHistory(payment, from, detail, actor);
    }

    private void recordHistory(Payment payment, PaymentStatus from, String detail, String actor) {
        historyRepository.save(new PaymentStatusChange(
                payment.getPaymentId(), from, payment.getStatus(), detail, actor, clock.instant()));
    }

    private void publish(Payment payment, String eventType) {
        Map<String, String> data = new HashMap<>();
        data.put("userId", String.valueOf(payment.getUserId()));
        data.put("reference", payment.getReference());
        data.put("amount", payment.getAmount().toPlainString());
        data.put("total", payment.getTotalAmount().toPlainString());
        if (payment.getAgentId() != null) {
            data.put("agentId", String.valueOf(payment.getAgentId()));
        }
        if (payment.getFailureReason() != null) {
            data.put("reason", payment.getFailureReason());
        }
        outbox.add(eventType, data);
    }

    private static String actorOf(PaymentCommand command) {
        return command.agentId() == null ? "user:" + command.customerId() : "agent:" + command.agentId();
    }

    private static String newReference() {
        return "PL-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase();
    }
}

package com.paylink.reconciliation;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paylink.catalog.BillerCatalogService;
import com.paylink.integration.BillerIntegrationService;
import com.paylink.integration.BillerOperationResult;
import com.paylink.integration.SettlementLine;
import com.paylink.payment.Payment;
import com.paylink.payment.PaymentService;
import com.paylink.payment.PaymentStatus;
import com.paylink.settings.SettingKey;
import com.paylink.settings.SettingsService;

/**
 * Compares one settlement file with PayLink's own payments.
 *
 * UNKNOWN payments are closed here, because the file is the proof that was missing.
 * Every other difference is only reported: a person decides what to do about it.
 */
@Service
public class ReconciliationService {

    private final SettlementFileRepository fileRepository;
    private final ReconciliationRecordRepository recordRepository;
    private final BillerIntegrationService billerIntegration;
    private final BillerCatalogService catalogService;
    private final PaymentService paymentService;
    private final SettingsService settings;
    private final Clock clock;

    public ReconciliationService(SettlementFileRepository fileRepository,
                                 ReconciliationRecordRepository recordRepository,
                                 BillerIntegrationService billerIntegration, BillerCatalogService catalogService,
                                 PaymentService paymentService, SettingsService settings, Clock clock) {
        this.fileRepository = fileRepository;
        this.recordRepository = recordRepository;
        this.billerIntegration = billerIntegration;
        this.catalogService = catalogService;
        this.paymentService = paymentService;
        this.settings = settings;
        this.clock = clock;
    }

    /** Safe to call twice: a processed file is skipped. */
    @Transactional
    public void reconcile(Long settlementFileId) {
        SettlementFile file = fileRepository.findWithLockBySettlementFileId(settlementFileId).orElseThrow();
        if (file.getStatus() == SettlementFile.Status.PROCESSED) {
            return;
        }
        Long billerId = catalogService.getBillerByCode(file.getBillerCode()).getBillerId();

        Set<String> references = new HashSet<>();
        for (SettlementLine line : billerIntegration.parseSettlementFile(file.getBillerCode(), file.getContent())) {
            boolean repeated = !references.add(line.paymentReference());
            compareLine(file, billerId, line, repeated);
        }
        checkPaymentsMissingInFile(file, billerId, references);

        file.markProcessed(clock.instant());
        fileRepository.save(file);
    }

    // ---------- What the biller lists ----------

    private void compareLine(SettlementFile file, Long billerId, SettlementLine line, boolean repeated) {
        Optional<Payment> found = paymentService.findByReference(line.paymentReference())
                .filter(payment -> payment.getBillerId().equals(billerId));

        if (found.isEmpty()) {
            addRecord(file, line.paymentReference(), ReconciliationResult.UNKNOWN_REFERENCE, null, line.amount(),
                    "The biller lists a payment that PayLink does not know");
            return;
        }
        Payment payment = found.get();
        if (repeated) {
            addRecord(file, line.paymentReference(), ReconciliationResult.DUPLICATE_IN_FILE, payment, line.amount(),
                    "The biller lists this payment more than once");
            return;
        }
        if (payment.getAmount().compareTo(line.amount()) != 0) {
            addRecord(file, line.paymentReference(), ReconciliationResult.AMOUNT_MISMATCH, payment, line.amount(),
                    "The amounts are different");
            return;
        }

        switch (payment.getStatus()) {
            case COMPLETED -> addRecord(file, payment.getReference(), ReconciliationResult.MATCHED, payment,
                    line.amount(), "Both sides agree");
            case SENT_TO_BILLER, UNKNOWN -> {
                addRecord(file, payment.getReference(), ReconciliationResult.RESOLVED_AS_COMPLETED, payment,
                        line.amount(), "The settlement file confirms the payment");
                paymentService.resolveFromSettlement(payment.getPaymentId(),
                        BillerOperationResult.confirmed(line.billerReference()));
            }
            case INITIATED, FUNDS_HELD, REJECTED, FAILED, REFUNDED ->
                addRecord(file, payment.getReference(), ReconciliationResult.PAID_AT_BILLER_BUT_NOT_IN_PAYLINK, payment,
                        line.amount(), "The biller was paid but PayLink has the payment as " + payment.getStatus());
        }
    }

    // ---------- What the biller does not list ----------

    private void checkPaymentsMissingInFile(SettlementFile file, Long billerId, Set<String> references) {
        LocalDate day = file.getBusinessDate();
        Instant dayStart = day.atStartOfDay(clock.getZone()).toInstant();
        Instant dayEnd = day.plusDays(1).atStartOfDay(clock.getZone()).toInstant();
        Duration grace = Duration.ofMinutes(settings.getInt(SettingKey.RECONCILIATION_GRACE_MINUTES));

        // Payments of the last minutes before midnight may be in the next day's file instead.
        // They are decided one file later, and only if the file of their own day was processed too.
        // A file that was uploaded before the day ended is incomplete and does not count.
        boolean previousDayProcessed = fileRepository
                .existsByBillerCodeAndBusinessDateAndStatusAndCreatedAtGreaterThanEqual(
                        file.getBillerCode(), day.minusDays(1), SettlementFile.Status.PROCESSED, dayStart);
        Instant from = previousDayProcessed ? dayStart.minus(grace) : dayStart;
        boolean dayIsOver = !file.getCreatedAt().isBefore(dayEnd);

        List<Payment> candidates = paymentService.findByBiller(billerId,
                List.of(PaymentStatus.COMPLETED, PaymentStatus.UNKNOWN), from, dayEnd);

        for (Payment payment : candidates) {
            if (references.contains(payment.getReference())) {
                continue;
            }
            boolean canDecide = dayIsOver && payment.getCreatedAt().isBefore(dayEnd.minus(grace));

            if (payment.getStatus() == PaymentStatus.UNKNOWN && canDecide) {
                addRecord(file, payment.getReference(), ReconciliationResult.RESOLVED_AS_FAILED, payment, null,
                        "The biller never received the payment, so the money was returned");
                paymentService.resolveFromSettlement(payment.getPaymentId(), BillerOperationResult.refused(
                        "NOT_IN_SETTLEMENT", "The biller did not receive the payment"));
            } else if (canDecide && !wasMatchedInEarlierFile(payment, dayStart)) {
                addRecord(file, payment.getReference(), ReconciliationResult.MISSING_AT_BILLER, payment, null,
                        "PayLink charged the customer but the biller does not list the payment");
            } else if (!canDecide) {
                addRecord(file, payment.getReference(), ReconciliationResult.WAITING_FOR_NEXT_FILE, payment, null,
                        "Not listed yet, the next settlement file will decide");
            }
        }
    }

    /** A COMPLETED payment from just before midnight is normal if the file of its own day listed it. */
    private boolean wasMatchedInEarlierFile(Payment payment, Instant dayStart) {
        return payment.getCreatedAt().isBefore(dayStart)
                && recordRepository.existsByPaymentReferenceAndResultIn(payment.getReference(),
                        List.of(ReconciliationResult.MATCHED, ReconciliationResult.RESOLVED_AS_COMPLETED));
    }

    private void addRecord(SettlementFile file, String reference, ReconciliationResult result,
                        Payment payment, BigDecimal billerAmount, String description) {
        recordRepository.save(new ReconciliationRecord(file.getSettlementFileId(), reference, result,
                payment, billerAmount, description, clock.instant()));
    }
}

package com.paylink.accounts;

import java.math.BigDecimal;
import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.paylink.audit.AuditService;

/**
 * The only place that writes ledger entries. Each entry also writes its audit record in the
 * same transaction, so a money movement without an audit record cannot exist.
 */
@Service
public class LedgerService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final LedgerEntryRepository repository;
    private final AuditService auditService;
    private final Clock clock;

    public LedgerService(LedgerEntryRepository repository, AuditService auditService, Clock clock) {
        this.repository = repository;
        this.auditService = auditService;
        this.clock = clock;
    }

    /** MANDATORY: money may only move inside a transaction that the caller already opened. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void post(Long walletId, Long paymentId, LedgerEntryType type,
                     BigDecimal availableDelta, BigDecimal heldDelta, String description, String actor) {

        if (availableDelta.signum() == 0 && heldDelta.signum() == 0) {
            return;
        }
        LedgerEntry entry = repository.save(new LedgerEntry(
                walletId, paymentId, type, availableDelta, heldDelta, description, clock.instant()));

        BigDecimal auditedAmount = availableDelta.signum() != 0 ? availableDelta : heldDelta;
        auditService.recordMoney(actor, type.name(), walletId, entry.getEntryId(), auditedAmount, description);
    }

    public void postAvailable(Long walletId, Long paymentId, LedgerEntryType type,
                              BigDecimal delta, String description, String actor) {
        post(walletId, paymentId, type, delta, ZERO, description, actor);
    }
}

package com.paylink.audit;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLogRepository repository;
    private final Clock clock;

    public AuditService(AuditLogRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public void recordAction(String actor, String action, String entityType, String entityId, String reason) {
        repository.save(new AuditLog(actor, action, entityType, entityId, null, null, reason, clock.instant()));
    }

    /** Called by the ledger for every entry it writes, in the same transaction. */
    @Transactional
    public void recordMoney(String actor, String action, Long walletId, Long ledgerEntryId,
                            BigDecimal amount, String reason) {
        repository.save(new AuditLog(actor, action, "WALLET", String.valueOf(walletId),
                ledgerEntryId, amount, reason, clock.instant()));
    }

    public List<AuditLog> latest() {
        return repository.findTop200ByOrderByAuditIdDesc();
    }

    public List<AuditLog> forEntity(String entityType, String entityId) {
        return repository.findByEntityTypeAndEntityIdOrderByAuditIdAsc(entityType, entityId);
    }
}

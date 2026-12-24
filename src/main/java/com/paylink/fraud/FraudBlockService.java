package com.paylink.fraud;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.paylink.audit.AuditService;

@Service
public class FraudBlockService {

    private final FraudBlockRepository repository;
    private final AuditService auditService;
    private final Clock clock;

    public FraudBlockService(FraudBlockRepository repository, AuditService auditService, Clock clock) {
        this.repository = repository;
        this.auditService = auditService;
        this.clock = clock;
    }

    /** blockedUntil == null blocks the account until support unblocks it. */
    @Transactional
    public FraudBlock blockUser(Long userId, Instant blockedUntil, String reason, String actor) {
        FraudBlock block = repository.findByUserId(userId).orElseGet(() -> new FraudBlock(userId));
        block.block(blockedUntil, reason, actor, clock.instant());
        auditService.recordAction(actor, "ACCOUNT_BLOCKED", "USER", String.valueOf(userId), reason);
        return repository.save(block);
    }

    @Transactional
    public void unblockUser(Long userId, String actor) {
        repository.findByUserId(userId).ifPresent(block -> {
            repository.delete(block);
            auditService.recordAction(actor, "ACCOUNT_UNBLOCKED", "USER", String.valueOf(userId), "Unblocked by support");
        });
    }

    public Optional<FraudBlock> findActiveBlock(Long userId) {
        return repository.findByUserId(userId).filter(block -> block.isActive(clock.instant()));
    }
}

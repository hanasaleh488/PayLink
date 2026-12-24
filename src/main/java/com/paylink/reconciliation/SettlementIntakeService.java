package com.paylink.reconciliation;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.paylink.audit.AuditService;
import com.paylink.catalog.BillerCatalogService;
import com.paylink.common.exception.ResourceNotFoundException;
import com.paylink.integration.BillerIntegrationService;
import com.paylink.messaging.EventType;
import com.paylink.messaging.OutboxService;

/** Stores a settlement file and announces it. The comparison happens in the reconciliation worker. */
@Service
public class SettlementIntakeService {

    private final SettlementFileRepository fileRepository;
    private final ReconciliationRecordRepository recordRepository;
    private final BillerCatalogService catalogService;
    private final BillerIntegrationService billerIntegration;
    private final OutboxService outbox;
    private final AuditService auditService;
    private final Clock clock;

    public SettlementIntakeService(SettlementFileRepository fileRepository,
                                   ReconciliationRecordRepository recordRepository,
                                   BillerCatalogService catalogService, BillerIntegrationService billerIntegration,
                                   OutboxService outbox, AuditService auditService, Clock clock) {
        this.fileRepository = fileRepository;
        this.recordRepository = recordRepository;
        this.catalogService = catalogService;
        this.billerIntegration = billerIntegration;
        this.outbox = outbox;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public SettlementFile receive(String billerCode, LocalDate businessDate, String content, String uploadedBy) {
        catalogService.getBillerByCode(billerCode);
        if (!billerIntegration.supports(billerCode)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This biller is not connected yet");
        }
        if (businessDate.isAfter(LocalDate.now(clock))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The date is in the future");
        }
        try {
            billerIntegration.parseSettlementFile(billerCode, content);
        } catch (IllegalArgumentException | ArithmeticException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid settlement file: " + ex.getMessage());
        }

        SettlementFile file = fileRepository.save(
                new SettlementFile(billerCode, businessDate, content, uploadedBy, clock.instant()));
        auditService.recordAction(uploadedBy, "SETTLEMENT_RECEIVED", "SETTLEMENT_FILE",
                String.valueOf(file.getSettlementFileId()), billerCode + " " + businessDate);
        outbox.add(EventType.SETTLEMENT_RECEIVED, Map.of("settlementFileId", String.valueOf(file.getSettlementFileId())));
        return file;
    }

    /** True when the complete file is here. A file uploaded during the same day is not complete. */
    public boolean isCompleteFileReceived(String billerCode, LocalDate businessDate) {
        return fileRepository.existsByBillerCodeAndBusinessDateAndCreatedAtGreaterThanEqual(billerCode, businessDate,
                businessDate.plusDays(1).atStartOfDay(clock.getZone()).toInstant());
    }

    public List<SettlementFile> getLatestFiles() {
        return fileRepository.findTop50ByOrderBySettlementFileIdDesc();
    }

    public SettlementFile getFile(Long id) {
        return fileRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reconciliation report not found"));
    }

    public List<ReconciliationRecord> getRecords(Long settlementFileId) {
        return recordRepository.findBySettlementFileIdOrderByReconciliationIdAsc(settlementFileId);
    }
}

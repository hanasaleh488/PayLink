package com.paylink.reconciliation;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationRecordRepository extends JpaRepository<ReconciliationRecord, Long> {

    List<ReconciliationRecord> findBySettlementFileIdOrderByReconciliationIdAsc(Long settlementFileId);

    boolean existsByPaymentReferenceAndResultIn(String paymentReference, Collection<ReconciliationResult> results);
}

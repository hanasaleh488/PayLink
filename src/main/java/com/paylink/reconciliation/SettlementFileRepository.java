package com.paylink.reconciliation;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

public interface SettlementFileRepository extends JpaRepository<SettlementFile, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<SettlementFile> findWithLockBySettlementFileId(Long settlementFileId);

    boolean existsByBillerCodeAndBusinessDateAndCreatedAtGreaterThanEqual(
            String billerCode, LocalDate businessDate, Instant createdFrom);

    boolean existsByBillerCodeAndBusinessDateAndStatusAndCreatedAtGreaterThanEqual(
            String billerCode, LocalDate businessDate, SettlementFile.Status status, Instant createdFrom);

    List<SettlementFile> findTop50ByOrderBySettlementFileIdDesc();
}

package com.paylink.accounts;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    @Query(value = "select coalesce(sum(available_delta), 0.00) from ledger_entries where wallet_id = :walletId",
            nativeQuery = true)
    BigDecimal sumAvailable(@Param("walletId") Long walletId);

    @Query(value = "select coalesce(sum(held_delta), 0.00) from ledger_entries where wallet_id = :walletId",
            nativeQuery = true)
    BigDecimal sumHeld(@Param("walletId") Long walletId);

    List<LedgerEntry> findTop200ByWalletIdOrderByEntryIdDesc(Long walletId);
}

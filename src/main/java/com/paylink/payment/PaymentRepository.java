package com.paylink.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    /** Two answers for the same payment are handled one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Payment> findWithLockByPaymentId(Long paymentId);

    Optional<Payment> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

    Optional<Payment> findByReference(String reference);

    Optional<Payment> findByPaymentIdAndUserId(Long paymentId, Long userId);

    List<Payment> findTop100ByUserIdOrderByPaymentIdDesc(Long userId);

    List<Payment> findByBillerIdAndStatusInAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            Long billerId, Collection<PaymentStatus> statuses, Instant from, Instant to);

    @Query(value = "select count(*) from payments where user_id = :userId and created_at > :since "
            + "and status <> 'REJECTED'", nativeQuery = true)
    long countSince(@Param("userId") Long userId, @Param("since") Instant since);

    @Query(value = "select coalesce(sum(amount), 0.00) from payments where user_id = :userId and created_at >= :since "
            + "and status not in ('REJECTED', 'FAILED', 'REFUNDED')", nativeQuery = true)
    BigDecimal sumAmountSince(@Param("userId") Long userId, @Param("since") Instant since);

    @Query(value = "select payment_id from payments where status = 'UNKNOWN' and next_query_at <= :now "
            + "order by next_query_at limit 100", nativeQuery = true)
    List<Long> findIdsDueForQuery(@Param("now") Instant now);

    @Query(value = "select payment_id from payments where status = :status and updated_at <= :before "
            + "order by updated_at limit 100", nativeQuery = true)
    List<Long> findIdsStuckIn(@Param("status") String status, @Param("before") Instant before);
}

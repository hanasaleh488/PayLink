package com.paylink.payment.refund;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

public interface RefundRequestRepository extends JpaRepository<RefundRequest, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefundRequest> findWithLockByRefundRequestId(Long refundRequestId);

    List<RefundRequest> findByStatusOrderByRefundRequestIdAsc(RefundRequest.Status status);

    List<RefundRequest> findByPaymentId(Long paymentId);
}

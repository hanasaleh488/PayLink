package com.paylink.payment;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentStatusChangeRepository extends JpaRepository<PaymentStatusChange, Long> {

    List<PaymentStatusChange> findByPaymentIdOrderByHistoryIdAsc(Long paymentId);
}

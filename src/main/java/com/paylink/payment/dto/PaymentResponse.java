package com.paylink.payment.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.paylink.payment.Payment;

public record PaymentResponse(
        Long paymentId, String reference, Long serviceId, String billReference,
        BigDecimal amount, BigDecimal fee, BigDecimal totalAmount,
        String status, String message, String billerReference, Instant createdAt
) {

    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(payment.getPaymentId(), payment.getReference(), payment.getServiceId(),
                payment.getBillReference(), payment.getAmount(), payment.getFee(), payment.getTotalAmount(),
                payment.getStatus().name(), messageFor(payment), payment.getBillerReference(), payment.getCreatedAt());
    }

    private static String messageFor(Payment payment) {
        return switch (payment.getStatus()) {
            case COMPLETED -> "Payment completed";
            case REJECTED -> "Payment rejected: " + payment.getFailureReason();
            case FAILED, REFUNDED -> "Payment failed and the money was returned: " + payment.getFailureReason();
            case INITIATED, FUNDS_HELD, SENT_TO_BILLER, UNKNOWN ->
                    "Your payment is being processed. The money stays reserved until the biller answers.";
        };
    }
}

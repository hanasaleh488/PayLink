package com.paylink.payment;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.common.exception.ResourceNotFoundException;
import com.paylink.payment.dto.PaymentDetails;

@RestController
@RequestMapping("/api/support/payments")
public class SupportPaymentController {

    private final PaymentService paymentService;

    public SupportPaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/{reference}")
    public PaymentDetails findByReference(@PathVariable("reference") String reference) {
        Payment payment = paymentService.findByReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        return PaymentDetails.from(payment,
                paymentService.getHistory(payment.getPaymentId()),
                paymentService.getAttempts(payment.getPaymentId()));
    }
}

package com.paylink.payment;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.accounts.UserService;
import com.paylink.payment.dto.CreatePaymentRequest;
import com.paylink.payment.dto.PaymentResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final UserService userService;

    public PaymentController(PaymentService paymentService, UserService userService) {
        this.paymentService = paymentService;
        this.userService = userService;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @Valid @RequestBody CreatePaymentRequest request, Authentication authentication) {

        return toResponse(paymentService.pay(new PaymentCommand(
                currentUserId(authentication), null, request.serviceId(),
                request.billReference().trim(), request.amount(), request.idempotencyKey())));
    }

    @GetMapping
    public List<PaymentResponse> getMyPayments(Authentication authentication) {
        return paymentService.getPaymentsOf(currentUserId(authentication)).stream()
                .map(PaymentResponse::from)
                .toList();
    }

    @GetMapping("/{paymentId}")
    public PaymentResponse getPaymentDetails(@PathVariable("paymentId") Long paymentId, Authentication authentication) {
        return PaymentResponse.from(paymentService.getOwnPayment(currentUserId(authentication), paymentId));
    }

    /** 201 = finished, 202 = still being processed, 422 = rejected by our own checks. */
    static ResponseEntity<PaymentResponse> toResponse(Payment payment) {
        HttpStatus status = switch (payment.getStatus()) {
            case COMPLETED, FAILED, REFUNDED -> HttpStatus.CREATED;
            case REJECTED -> HttpStatus.UNPROCESSABLE_CONTENT;
            case INITIATED, FUNDS_HELD, SENT_TO_BILLER, UNKNOWN -> HttpStatus.ACCEPTED;
        };
        return ResponseEntity.status(status).body(PaymentResponse.from(payment));
    }

    private Long currentUserId(Authentication authentication) {
        return userService.getByEmail(authentication.getName()).getUserId();
    }
}

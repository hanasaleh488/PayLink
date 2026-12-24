package com.paylink.payment;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.accounts.User;
import com.paylink.accounts.UserService;
import com.paylink.payment.dto.AgentPaymentRequest;
import com.paylink.payment.dto.PaymentResponse;

import jakarta.validation.Valid;

/** The customer hands cash to the agent, so the money comes from the agent's wallet. */
@RestController
@RequestMapping("/api/agent/payments")
public class AgentPaymentController {

    private final PaymentService paymentService;
    private final UserService userService;

    public AgentPaymentController(PaymentService paymentService, UserService userService) {
        this.paymentService = paymentService;
        this.userService = userService;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> createAgentPayment(
            @Valid @RequestBody AgentPaymentRequest request, Authentication authentication) {

        User agent = userService.getByEmail(authentication.getName());
        User customer = userService.getCustomerByEmail(request.customerEmail());

        return PaymentController.toResponse(paymentService.pay(new PaymentCommand(
                customer.getUserId(), agent.getUserId(), request.serviceId(),
                request.billReference().trim(), request.amount(), request.idempotencyKey())));
    }
}

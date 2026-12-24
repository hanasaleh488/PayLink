package com.paylink.payment.refund;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.accounts.UserService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
public class RefundController {

    public record CreateRefundRequest(@NotBlank @Size(max = 200) String reason) {
    }

    private final RefundService refundService;
    private final UserService userService;

    public RefundController(RefundService refundService, UserService userService) {
        this.refundService = refundService;
        this.userService = userService;
    }

    @PostMapping("/api/payments/{paymentId}/refund-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public RefundRequest requestRefund(@PathVariable("paymentId") Long paymentId,
                                       @Valid @RequestBody CreateRefundRequest request,
                                       Authentication authentication) {
        Long userId = userService.getByEmail(authentication.getName()).getUserId();
        return refundService.request(userId, paymentId, request.reason());
    }

    @GetMapping("/api/support/refund-requests")
    public List<RefundRequest> getPendingRequests() {
        return refundService.getPending();
    }

    @PostMapping("/api/support/refund-requests/{id}/approve")
    public RefundRequest approve(@PathVariable("id") Long id, Authentication authentication) {
        return refundService.approve(id, authentication.getName());
    }

    @PostMapping("/api/support/refund-requests/{id}/reject")
    public RefundRequest reject(@PathVariable("id") Long id, Authentication authentication) {
        return refundService.reject(id, authentication.getName());
    }
}

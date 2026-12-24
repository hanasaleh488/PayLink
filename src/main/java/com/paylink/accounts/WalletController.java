package com.paylink.accounts;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.accounts.dto.AgentTopUpRequest;
import com.paylink.accounts.dto.TopUpRequest;

import jakarta.validation.Valid;

@RestController
public class WalletController {

    private final WalletService walletService;
    private final UserService userService;

    public WalletController(WalletService walletService, UserService userService) {
        this.walletService = walletService;
        this.userService = userService;
    }

    @GetMapping("/api/wallet")
    public WalletBalance getBalance(Authentication authentication) {
        return walletService.getBalance(currentUserId(authentication));
    }

    @GetMapping("/api/wallet/transactions")
    public List<LedgerEntry> getTransactions(Authentication authentication) {
        return walletService.getTransactions(currentUserId(authentication));
    }

    @PostMapping("/api/wallet/topups")
    public WalletBalance topUp(@Valid @RequestBody TopUpRequest request, Authentication authentication) {
        return walletService.topUpByCard(currentUserId(authentication),
                request.amount(), request.cardToken(), request.idempotencyKey());
    }

    /** Returns the agent's own balance; the customer's balance stays private. */
    @PostMapping("/api/agent/wallet-topups")
    public WalletBalance topUpForCustomer(@Valid @RequestBody AgentTopUpRequest request, Authentication authentication) {
        User customer = userService.getCustomerByEmail(request.customerEmail());
        return walletService.topUpByAgent(currentUserId(authentication), customer.getUserId(),
                request.amount(), request.idempotencyKey());
    }

    private Long currentUserId(Authentication authentication) {
        return userService.getByEmail(authentication.getName()).getUserId();
    }
}

package com.paylink.fraud;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.accounts.UserService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/support/accounts/{userId}")
public class AccountBlockController {

    public record BlockRequest(@NotBlank @Size(max = 200) String reason) {
    }

    private final FraudBlockService blockService;
    private final UserService userService;

    public AccountBlockController(FraudBlockService blockService, UserService userService) {
        this.blockService = blockService;
        this.userService = userService;
    }

    @PostMapping("/block")
    public FraudBlock block(@PathVariable("userId") Long userId, @Valid @RequestBody BlockRequest request,
                            Authentication authentication) {
        userService.getById(userId);
        return blockService.blockUser(userId, null, request.reason(), authentication.getName());
    }

    @PostMapping("/unblock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unblock(@PathVariable("userId") Long userId, Authentication authentication) {
        blockService.unblockUser(userId, authentication.getName());
    }
}

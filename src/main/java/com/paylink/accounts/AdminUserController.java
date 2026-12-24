package com.paylink.accounts;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.accounts.dto.CreateStaffRequest;
import com.paylink.accounts.dto.UserResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createStaff(@Valid @RequestBody CreateStaffRequest request, Authentication authentication) {
        return UserResponse.from(
                userService.createStaff(request.account(), request.role(), authentication.getName()));
    }

    @PostMapping("/{userId}/verify")
    public UserResponse verifyCustomer(@PathVariable("userId") Long userId, Authentication authentication) {
        return UserResponse.from(userService.verifyCustomer(userId, authentication.getName()));
    }
}

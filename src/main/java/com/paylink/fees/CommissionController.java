package com.paylink.fees;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.paylink.accounts.UserService;

@RestController
@RequestMapping("/api/agent/commissions")
public class CommissionController {

    private final CommissionService commissionService;
    private final UserService userService;

    public CommissionController(CommissionService commissionService, UserService userService) {
        this.commissionService = commissionService;
        this.userService = userService;
    }

    @GetMapping
    public List<Commission> getMyCommissions(Authentication authentication) {
        return commissionService.getCommissions(userService.getByEmail(authentication.getName()).getUserId());
    }
}

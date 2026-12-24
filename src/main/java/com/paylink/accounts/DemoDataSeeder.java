package com.paylink.accounts;

import java.math.BigDecimal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.paylink.accounts.dto.RegisterRequest;

/** Creates one account per role for local demos. Never enable it on a public server. */
@Component
@ConditionalOnProperty(name = "paylink.demo-data", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final String DEMO_PASSWORD = "Paylink-demo-1";

    private final UserRepository userRepository;
    private final UserService userService;
    private final WalletService walletService;

    public DemoDataSeeder(UserRepository userRepository, UserService userService, WalletService walletService) {
        this.userRepository = userRepository;
        this.userService = userService;
        this.walletService = walletService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.existsByEmail("admin@paylink.test")) {
            return;
        }
        userService.createStaff(account("Demo Admin", "admin@paylink.test", "01000000001"), UserRole.ADMIN, "demo-data");
        userService.createStaff(account("Demo Support", "support@paylink.test", "01000000002"), UserRole.SUPPORT, "demo-data");
        User agent = userService.createStaff(
                account("Demo Agent", "agent@paylink.test", "01000000003"), UserRole.AGENT, "demo-data");
        User sara = userService.registerCustomer(account("Sara Demo", "sara@paylink.test", "01000000004"));
        walletService.topUpByCard(agent.getUserId(), new BigDecimal("2000.00"), "tok_demo", "demo-data");
        walletService.topUpByCard(sara.getUserId(), new BigDecimal("1000.00"), "tok_demo", "demo-data");
        log.info("Demo accounts created (see README.md for the logins)");
    }

    private static RegisterRequest account(String name, String email, String phone) {
        return new RegisterRequest(name, email, phone, DEMO_PASSWORD);
    }
}

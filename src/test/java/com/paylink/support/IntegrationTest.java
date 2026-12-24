package com.paylink.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.paylink.accounts.User;
import com.paylink.accounts.UserRole;
import com.paylink.accounts.UserService;
import com.paylink.accounts.WalletBalance;
import com.paylink.accounts.WalletService;
import com.paylink.accounts.dto.RegisterRequest;
import com.paylink.messaging.OutboxRelay;
import com.paylink.mockbillers.MockBillerServer;
import com.paylink.notification.NotificationDispatcher;
import com.paylink.payment.Payment;
import com.paylink.payment.PaymentCommand;
import com.paylink.payment.PaymentService;

/** Starts the whole application once, with a real PostgreSQL database and the mock billers. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(IntegrationTest.ClockOverride.class)
public abstract class IntegrationTest {

    protected static final String METER = "12345678";
    protected static final String PHONE = "01012345678";

    protected static final MockBillerServer MOCKS = startMocks();

    @TestConfiguration
    static class ClockOverride {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock();
        }
    }

    @LocalServerPort
    protected int port;

    @Autowired
    protected MutableClock clock;
    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected UserService userService;
    @Autowired
    protected WalletService walletService;
    @Autowired
    protected PaymentService paymentService;
    @Autowired
    protected OutboxRelay outboxRelay;
    @Autowired
    protected NotificationDispatcher notificationDispatcher;

    private static MockBillerServer startMocks() {
        try {
            return new MockBillerServer(0, "electroco-dev-secret", "topupnet-dev-secret");
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @DynamicPropertySource
    static void useMocks(DynamicPropertyRegistry registry) {
        registry.add("MOCKS_URL", () -> "http://localhost:" + MOCKS.port());
    }

    @BeforeEach
    void startClean() {
        MOCKS.reset();
        clock.reset();
        jdbc.execute("truncate users, wallets, payments, outbox_events, audit_log, settlement_files, promotions "
                + "restart identity cascade");
        jdbc.execute("insert into wallets (system_code) values ('CASH_IN'), ('BILLER_CLEARING'), ('FEE_INCOME')");
        setSetting("biller.timeout-ms", "10000");
        setSetting("fraud.velocity.max-payments", "5");
    }

    protected void setSetting(String key, String value) {
        jdbc.update("update system_settings set setting_value = ? where setting_key = ?", value, key);
    }

    protected Long serviceId(String serviceType) {
        return jdbc.queryForObject("select service_id from services where service_type = ?", Long.class, serviceType);
    }

    protected Long billerId(String code) {
        return jdbc.queryForObject("select biller_id from billers where code = ?", Long.class, code);
    }

    protected User newCustomer(String balance) {
        return newUser(UserRole.CUSTOMER, balance);
    }

    protected User newAgent(String balance) {
        return newUser(UserRole.AGENT, balance);
    }

    protected User newUser(UserRole role, String balance) {
        String email = UUID.randomUUID() + "@test.example";
        RegisterRequest request = new RegisterRequest("Test User", email, PHONE, "secret-password");
        User user = role == UserRole.CUSTOMER
                ? userService.registerCustomer(request)
                : userService.createStaff(request, role, "test");
        if (balance != null) {
            walletService.topUpByCard(user.getUserId(), money(balance), "tok_test", "initial");
        }
        return user;
    }

    protected Payment pay(User customer, String serviceType, String amount, String key) {
        return paymentService.pay(command(customer, null, serviceType, amount, key));
    }

    protected PaymentCommand command(User customer, User agent, String serviceType, String amount, String key) {
        return new PaymentCommand(customer.getUserId(), agent == null ? null : agent.getUserId(),
                serviceId(serviceType), "MOBILE".equals(serviceType) ? PHONE : METER, money(amount), key);
    }

    /** Delivers all events and messages that are due now. */
    protected void runNotificationJobs() {
        outboxRelay.publishDueEvents();
        notificationDispatcher.sendDueNotifications();
    }

    protected WalletBalance balance(User user) {
        return walletService.getBalance(user.getUserId());
    }

    protected static BigDecimal money(String amount) {
        return new BigDecimal(amount);
    }
}

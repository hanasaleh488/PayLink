package com.paylink.fees;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.server.ResponseStatusException;

import com.paylink.fees.FeeAdminService.FeeRuleRequest;
import com.paylink.settings.SettingsService;
import com.paylink.support.IntegrationTest;

class FeeAdministrationTest extends IntegrationTest {

    @Autowired
    private FeeCalculationService feeService;
    @Autowired
    private FeeAdminService feeAdminService;
    @Autowired
    private SettingsService settingsService;

    @Test
    void promotionMakesTheFeeZeroForOneBillerOnly() {
        LocalDate today = LocalDate.now(clock);
        feeAdminService.createPromotion(billerId("ELECTROCO"), today, today.plusDays(1), "admin");

        assertEquals(money("0.00"), fee("ELECTROCO", "ELECTRICITY"));
        assertEquals(money("2.50"), fee("AQUACO", "WATER"));

        clock.advance(Duration.ofDays(1));
        assertEquals(money("0.00"), fee("ELECTROCO", "ELECTRICITY")); // the end date is included
        clock.advance(Duration.ofDays(1));
        assertEquals(money("2.50"), fee("ELECTROCO", "ELECTRICITY"));
    }

    @Test
    void onlyOnePromotionPerPeriod() {
        LocalDate today = LocalDate.now(clock);
        feeAdminService.createPromotion(billerId("ELECTROCO"), today, today.plusDays(5), "admin");

        assertThrows(ResponseStatusException.class,
                () -> feeAdminService.createPromotion(billerId("AQUACO"), today.plusDays(5), today.plusDays(9), "admin"));
    }

    @Test
    void adminCanReplaceFeeRulesWithoutRedeploying() {
        Long service = serviceId("WATER");
        feeAdminService.replaceRules(service,
                List.of(new FeeRuleRequest(FeeType.FIXED, money("3.00"), null, null)), "admin");
        assertEquals(money("3.00"), fee("AQUACO", "WATER"));

        feeAdminService.replaceRules(service,
                List.of(new FeeRuleRequest(FeeType.FIXED, money("2.50"), null, null)), "admin");
        assertEquals(money("2.50"), fee("AQUACO", "WATER"));
    }

    @Test
    void refusesRulesThatDoNotCoverEveryAmount() {
        FeeRuleRequest limited = new FeeRuleRequest(FeeType.TIERED, money("2.00"), null, money("200.00"));

        assertThrows(ResponseStatusException.class,
                () -> feeAdminService.replaceRules(serviceId("WATER"), List.of(limited), "admin"));
    }

    @Test
    void settingsAreValidated() {
        assertThrows(ResponseStatusException.class, () -> settingsService.update("limit.payment.max", "a lot", "admin"));
        assertThrows(ResponseStatusException.class, () -> settingsService.update("no.such.key", "1", "admin"));
        assertEquals("5", settingsService.update("fraud.velocity.max-payments", "5", "admin").getSettingValue());
    }

    private BigDecimal fee(String biller, String service) {
        return feeService.calculateFee(billerId(biller), serviceId(service), money("100.00"));
    }
}

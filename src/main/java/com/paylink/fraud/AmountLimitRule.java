package com.paylink.fraud;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.paylink.settings.SettingKey;
import com.paylink.settings.SettingsService;

@Component
@Order(20)
public class AmountLimitRule implements FraudRule {

    private final SettingsService settings;

    public AmountLimitRule(SettingsService settings) {
        this.settings = settings;
    }

    @Override
    public Optional<String> check(FraudContext context) {
        BigDecimal min = settings.getDecimal(SettingKey.PAYMENT_MIN);
        BigDecimal max = settings.getDecimal(SettingKey.PAYMENT_MAX);

        if (context.amount().compareTo(min) < 0) {
            return Optional.of("The minimum payment is " + min + " EGP");
        }
        if (context.amount().compareTo(max) > 0) {
            return Optional.of("The maximum single payment is " + max + " EGP");
        }
        return Optional.empty();
    }
}

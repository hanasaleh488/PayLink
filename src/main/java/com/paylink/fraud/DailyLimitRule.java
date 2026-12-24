package com.paylink.fraud;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.paylink.accounts.VerificationStatus;
import com.paylink.settings.SettingKey;
import com.paylink.settings.SettingsService;

@Component
@Order(40)
public class DailyLimitRule implements FraudRule {

    private final PaymentActivity activity;
    private final SettingsService settings;
    private final Clock clock;

    public DailyLimitRule(PaymentActivity activity, SettingsService settings, Clock clock) {
        this.activity = activity;
        this.settings = settings;
        this.clock = clock;
    }

    @Override
    public Optional<String> check(FraudContext context) {
        BigDecimal limit = settings.getDecimal(context.verificationStatus() == VerificationStatus.VERIFIED
                ? SettingKey.DAILY_LIMIT_VERIFIED
                : SettingKey.DAILY_LIMIT_BASIC);

        // Midnight in the zone of the clock (Cairo), not in UTC.
        Instant startOfDay = context.now().atZone(clock.getZone()).toLocalDate()
                .atStartOfDay(clock.getZone()).toInstant();
        BigDecimal alreadyPaid = activity.totalPaidSince(context.userId(), startOfDay);

        return alreadyPaid.add(context.amount()).compareTo(limit) > 0
                ? Optional.of("Daily limit of " + limit + " EGP exceeded. Already paid today: " + alreadyPaid + " EGP")
                : Optional.empty();
    }
}

package com.paylink.fraud;

import java.time.Duration;
import java.util.Optional;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.paylink.settings.SettingKey;
import com.paylink.settings.SettingsService;

/** More than 5 payments in 60 seconds blocks the account for 10 minutes (FR-19). */
@Component
@Order(30)
public class VelocityRule implements FraudRule {

    private final PaymentActivity activity;
    private final FraudBlockService blockService;
    private final SettingsService settings;

    public VelocityRule(PaymentActivity activity, FraudBlockService blockService, SettingsService settings) {
        this.activity = activity;
        this.blockService = blockService;
        this.settings = settings;
    }

    @Override
    public Optional<String> check(FraudContext context) {
        int allowed = settings.getInt(SettingKey.VELOCITY_MAX_PAYMENTS);
        int windowSeconds = settings.getInt(SettingKey.VELOCITY_WINDOW_SECONDS);
        long earlier = activity.countPaymentsSince(context.userId(), context.now().minusSeconds(windowSeconds));

        if (earlier < allowed) {
            return Optional.empty();
        }
        int blockMinutes = settings.getInt(SettingKey.VELOCITY_BLOCK_MINUTES);
        String reason = "More than " + allowed + " payments in " + windowSeconds + " seconds";
        blockService.blockUser(context.userId(), context.now().plus(Duration.ofMinutes(blockMinutes)), reason, "fraud-check");
        return Optional.of(reason + ". Your account is blocked for " + blockMinutes + " minutes");
    }
}

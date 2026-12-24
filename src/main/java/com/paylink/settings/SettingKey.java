package com.paylink.settings;

/** Every business value an admin can change while the system is running. */
public enum SettingKey {

    DAILY_LIMIT_BASIC("limit.daily.basic", "[0-9]+(\\.[0-9]{1,2})?"),
    DAILY_LIMIT_VERIFIED("limit.daily.verified", "[0-9]+(\\.[0-9]{1,2})?"),
    PAYMENT_MIN("limit.payment.min", "[0-9]+(\\.[0-9]{1,2})?"),
    PAYMENT_MAX("limit.payment.max", "[0-9]+(\\.[0-9]{1,2})?"),
    VELOCITY_MAX_PAYMENTS("fraud.velocity.max-payments", "[1-9][0-9]{0,5}"),
    VELOCITY_WINDOW_SECONDS("fraud.velocity.window-seconds", "[1-9][0-9]{0,5}"),
    VELOCITY_BLOCK_MINUTES("fraud.velocity.block-minutes", "[1-9][0-9]{0,5}"),
    COMMISSION_PERCENT("commission.agent-percent", "100|[0-9]{1,2}(\\.[0-9]{1,2})?"),
    BILLER_TIMEOUT_MS("biller.timeout-ms", "[1-9][0-9]{2,5}"),
    BILLER_CALLBACK_WAIT_SECONDS("biller.callback-wait-seconds", "[1-9][0-9]{0,5}"),
    PAYMENT_RETRY_DELAYS("payment.retry-delays-minutes", "[1-9][0-9]{0,3}(,[1-9][0-9]{0,3})*"),
    NOTIFICATION_MAX_RETRIES("notification.max-retries", "[0-9]{1,2}"),
    NOTIFICATION_RETRY_DELAY_SECONDS("notification.retry-delay-seconds", "[1-9][0-9]{0,4}"),
    RECONCILIATION_GRACE_MINUTES("reconciliation.midnight-grace-minutes", "[0-9]{1,3}");

    private final String key;
    private final String pattern;

    SettingKey(String key, String pattern) {
        this.key = key;
        this.pattern = pattern;
    }

    public String key() {
        return key;
    }

    public boolean accepts(String value) {
        return value != null && value.matches(pattern);
    }

    public static SettingKey fromKey(String key) {
        for (SettingKey candidate : values()) {
            if (candidate.key.equals(key)) {
                return candidate;
            }
        }
        throw new IllegalArgumentException("Unknown setting: " + key);
    }
}

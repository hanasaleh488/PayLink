package com.paylink.messaging;

/** Event names. The part before the dot decides which queue receives the event. */
public final class EventType {

    public static final String PAYMENT_COMPLETED = "payment.completed";
    public static final String PAYMENT_FAILED = "payment.failed";
    public static final String PAYMENT_PROCESSING = "payment.processing";
    public static final String PAYMENT_REFUNDED = "payment.refunded";
    public static final String SETTLEMENT_RECEIVED = "settlement.received";

    private EventType() {
    }
}

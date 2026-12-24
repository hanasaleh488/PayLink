package com.paylink.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.paylink.payment.state.IllegalPaymentTransitionException;
import com.paylink.payment.state.PaymentEvent;
import com.paylink.payment.state.PaymentState;

class PaymentStateTest {

    /** Exactly the table in section 2.5 of the brief. */
    private static final Map<PaymentStatus, Map<PaymentEvent, PaymentStatus>> ALLOWED = Map.of(
            PaymentStatus.INITIATED, Map.of(
                    PaymentEvent.CHECKS_PASSED, PaymentStatus.FUNDS_HELD,
                    PaymentEvent.CHECKS_FAILED, PaymentStatus.REJECTED),
            PaymentStatus.FUNDS_HELD, Map.of(
                    PaymentEvent.REQUEST_SENT, PaymentStatus.SENT_TO_BILLER),
            PaymentStatus.SENT_TO_BILLER, Map.of(
                    PaymentEvent.BILLER_CONFIRMED, PaymentStatus.COMPLETED,
                    PaymentEvent.BILLER_REFUSED, PaymentStatus.FAILED,
                    PaymentEvent.BILLER_TIMED_OUT, PaymentStatus.UNKNOWN),
            PaymentStatus.UNKNOWN, Map.of(
                    PaymentEvent.BILLER_CONFIRMED, PaymentStatus.COMPLETED,
                    PaymentEvent.BILLER_REFUSED, PaymentStatus.FAILED),
            PaymentStatus.FAILED, Map.of(
                    PaymentEvent.HOLD_RELEASED, PaymentStatus.REFUNDED));

    @Test
    void allowsExactlyTheTransitionsOfTheBrief() {
        for (PaymentStatus status : PaymentStatus.values()) {
            for (PaymentEvent event : PaymentEvent.values()) {
                PaymentState state = PaymentState.of(status);
                PaymentStatus expected = ALLOWED.getOrDefault(status, Map.of()).get(event);

                assertEquals(status, state.status());
                if (expected != null) {
                    assertEquals(expected, state.on(event), status + " + " + event);
                } else {
                    assertThrows(IllegalPaymentTransitionException.class, () -> state.on(event), status + " + " + event);
                }
            }
        }
    }
}

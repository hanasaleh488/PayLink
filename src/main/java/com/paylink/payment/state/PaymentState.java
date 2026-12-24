package com.paylink.payment.state;

import com.paylink.payment.PaymentStatus;

/**
 * State pattern: every state answers which state comes next.
 * The default is to forbid everything, so each class lists only the events it allows.
 */
public abstract class PaymentState {

    public abstract PaymentStatus status();

    public PaymentStatus checksPassed() {
        throw forbidden(PaymentEvent.CHECKS_PASSED);
    }

    public PaymentStatus checksFailed() {
        throw forbidden(PaymentEvent.CHECKS_FAILED);
    }

    public PaymentStatus requestSent() {
        throw forbidden(PaymentEvent.REQUEST_SENT);
    }

    public PaymentStatus billerConfirmed() {
        throw forbidden(PaymentEvent.BILLER_CONFIRMED);
    }

    public PaymentStatus billerRefused() {
        throw forbidden(PaymentEvent.BILLER_REFUSED);
    }

    public PaymentStatus billerTimedOut() {
        throw forbidden(PaymentEvent.BILLER_TIMED_OUT);
    }

    public PaymentStatus holdReleased() {
        throw forbidden(PaymentEvent.HOLD_RELEASED);
    }

    public final PaymentStatus on(PaymentEvent event) {
        return switch (event) {
            case CHECKS_PASSED -> checksPassed();
            case CHECKS_FAILED -> checksFailed();
            case REQUEST_SENT -> requestSent();
            case BILLER_CONFIRMED -> billerConfirmed();
            case BILLER_REFUSED -> billerRefused();
            case BILLER_TIMED_OUT -> billerTimedOut();
            case HOLD_RELEASED -> holdReleased();
        };
    }

    private IllegalPaymentTransitionException forbidden(PaymentEvent event) {
        return new IllegalPaymentTransitionException(status(), event);
    }

    public static PaymentState of(PaymentStatus status) {
        return switch (status) {
            case INITIATED -> new InitiatedState();
            case FUNDS_HELD -> new FundsHeldState();
            case SENT_TO_BILLER -> new SentToBillerState();
            case UNKNOWN -> new UnknownState();
            case FAILED -> new FailedState();
            case COMPLETED, REJECTED, REFUNDED -> new FinalState(status);
        };
    }
}

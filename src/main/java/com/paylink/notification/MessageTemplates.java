package com.paylink.notification;

import com.paylink.messaging.DomainEvent;
import com.paylink.messaging.EventType;

/** The text of every message to customers. */
final class MessageTemplates {

    private MessageTemplates() {
    }

    static String textFor(DomainEvent event) {
        String reference = event.get("reference");
        // An agent paid from its own wallet, so the money also returns there and not to the customer.
        String wallet = event.get("agentId") == null ? "your wallet" : "the agent";

        return switch (event.type()) {
            case EventType.PAYMENT_COMPLETED -> "PayLink: your payment " + reference + " of "
                    + event.get("amount") + " EGP is complete. Total charged: " + event.get("total") + " EGP.";
            case EventType.PAYMENT_FAILED -> "PayLink: your payment " + reference + " failed. "
                    + event.get("reason") + ". " + event.get("total") + " EGP was returned to " + wallet + ".";
            case EventType.PAYMENT_PROCESSING -> "PayLink: your payment " + reference
                    + " is being processed. We will tell you when the biller confirms it.";
            case EventType.PAYMENT_REFUNDED -> "PayLink: your refund for payment " + reference + " was approved. "
                    + event.get("total") + " EGP was returned to " + wallet + ".";
            default -> throw new IllegalArgumentException("No template for " + event.type());
        };
    }
}

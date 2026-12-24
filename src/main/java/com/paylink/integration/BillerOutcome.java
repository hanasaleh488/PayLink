package com.paylink.integration;

public enum BillerOutcome {
    /** The biller has the money on the customer's bill. */
    CONFIRMED,
    /** The biller certainly did not take the payment. */
    REFUSED,
    /** The biller received the request and will answer later. */
    ACCEPTED,
    /** No clear answer: the biller may or may not have taken the payment. */
    UNKNOWN,
    /** The biller has no such payment yet. It may still arrive, so this is not a refusal. */
    NOT_FOUND
}

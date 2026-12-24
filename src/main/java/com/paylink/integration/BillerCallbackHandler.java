package com.paylink.integration;

/** Receives answers that a biller sends on its own initiative. Payment Processing implements it. */
public interface BillerCallbackHandler {

    /** Returns false when the answer was ignored because the payment already had a final result. */
    boolean handleCallback(String billerCode, String paymentReference, BillerOperationResult result);
}

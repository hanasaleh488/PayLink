package com.paylink.integration;

public record BillerOperationResult(BillerOutcome outcome, String billerReference, String code, String message) {

    public static BillerOperationResult confirmed(String billerReference) {
        return new BillerOperationResult(BillerOutcome.CONFIRMED, billerReference, "OK", "Payment confirmed by the biller");
    }

    public static BillerOperationResult accepted(String billerReference) {
        return new BillerOperationResult(BillerOutcome.ACCEPTED, billerReference, "ACCEPTED", "Waiting for the biller");
    }

    public static BillerOperationResult refused(String code, String message) {
        return new BillerOperationResult(BillerOutcome.REFUSED, null, code, message);
    }

    public static BillerOperationResult unknown(String code, String message) {
        return new BillerOperationResult(BillerOutcome.UNKNOWN, null, code, message);
    }

    public static BillerOperationResult notFound() {
        return new BillerOperationResult(BillerOutcome.NOT_FOUND, null, "NOT_FOUND", "The biller does not know this payment");
    }
}

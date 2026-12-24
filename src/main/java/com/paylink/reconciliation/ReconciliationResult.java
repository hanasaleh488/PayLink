package com.paylink.reconciliation;

public enum ReconciliationResult {
    /** Both sides agree. */
    MATCHED(false),
    /** The payment was UNKNOWN and the file proves that the biller has it. */
    RESOLVED_AS_COMPLETED(false),
    /** The payment was UNKNOWN and the biller never received it, so the money was returned. */
    RESOLVED_AS_FAILED(false),
    /** Too early to decide, the next file will tell. */
    WAITING_FOR_NEXT_FILE(false),

    /** The biller has the money but PayLink returned it to the customer (hard case 7). */
    PAID_AT_BILLER_BUT_NOT_IN_PAYLINK(true),
    /** PayLink charged the customer but the biller does not list the payment. */
    MISSING_AT_BILLER(true),
    AMOUNT_MISMATCH(true),
    UNKNOWN_REFERENCE(true),
    DUPLICATE_IN_FILE(true);

    private final boolean needsReview;

    ReconciliationResult(boolean needsReview) {
        this.needsReview = needsReview;
    }

    public boolean needsReview() {
        return needsReview;
    }
}

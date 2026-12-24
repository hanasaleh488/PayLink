package com.paylink.integration;

import java.math.BigDecimal;

/** amountDue is null for prepaid services such as mobile top-up, where the customer chooses the amount. */
public record BillInquiryResult(boolean found, String customerName, BigDecimal amountDue, String message) {

    public static BillInquiryResult found(String customerName, BigDecimal amountDue) {
        return new BillInquiryResult(true, customerName, amountDue, "Bill found");
    }

    public static BillInquiryResult notFound(String message) {
        return new BillInquiryResult(false, null, null, message);
    }
}

package com.paylink.integration;

import java.math.BigDecimal;

/** paymentReference is unique, so a biller that receives it twice can recognise the repetition. */
public record BillerPaymentRequest(String paymentReference, String billReference, BigDecimal amount) {
}

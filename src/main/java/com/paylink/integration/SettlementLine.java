package com.paylink.integration;

import java.math.BigDecimal;

public record SettlementLine(String paymentReference, String billerReference, BigDecimal amount) {
}

package com.paylink.catalog;

import java.math.BigDecimal;

/** What the other modules need to know about a service. They never see the entities. */
public record PayableService(
        Long serviceId, Long billerId, String billerCode, String billerName, String serviceName,
        String inputLabel, String inputPattern, BigDecimal minAmount, BigDecimal maxAmount
) {
}

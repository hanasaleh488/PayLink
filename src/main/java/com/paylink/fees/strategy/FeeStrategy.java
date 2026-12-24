package com.paylink.fees.strategy;

import java.math.BigDecimal;
import java.util.List;

import com.paylink.fees.FeeRule;
import com.paylink.fees.FeeType;

/**
 * Strategy pattern: one class per way of calculating a fee.
 * To add a new kind of fee, add a FeeType and one class that implements this interface.
 */
public interface FeeStrategy {

    FeeType type();

    /** The rules all belong to the same service and have this strategy's type. */
    BigDecimal calculate(List<FeeRule> rules, BigDecimal amount);
}

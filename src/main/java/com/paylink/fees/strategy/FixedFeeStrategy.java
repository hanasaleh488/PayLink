package com.paylink.fees.strategy;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Component;

import com.paylink.fees.FeeRule;
import com.paylink.fees.FeeType;

/** Electricity and water: always the same fee. */
@Component
public class FixedFeeStrategy implements FeeStrategy {

    @Override
    public FeeType type() {
        return FeeType.FIXED;
    }

    @Override
    public BigDecimal calculate(List<FeeRule> rules, BigDecimal amount) {
        return rules.get(0).getFeeValue();
    }
}

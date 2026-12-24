package com.paylink.fees.strategy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.stereotype.Component;

import com.paylink.fees.FeeRule;
import com.paylink.fees.FeeType;

/** Mobile top-up: a percentage of the amount, but never less than the minimum fee. */
@Component
public class PercentageFeeStrategy implements FeeStrategy {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    @Override
    public FeeType type() {
        return FeeType.PERCENTAGE;
    }

    @Override
    public BigDecimal calculate(List<FeeRule> rules, BigDecimal amount) {
        FeeRule rule = rules.get(0);
        BigDecimal fee = amount.multiply(rule.getFeeValue()).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        return rule.getMinFee() == null ? fee : fee.max(rule.getMinFee());
    }
}

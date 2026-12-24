package com.paylink.fees.strategy;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Component;

import com.paylink.fees.FeeRule;
import com.paylink.fees.FeeType;

/** Internet: the fee depends on which tier the amount falls into. */
@Component
public class TieredFeeStrategy implements FeeStrategy {

    @Override
    public FeeType type() {
        return FeeType.TIERED;
    }

    @Override
    public BigDecimal calculate(List<FeeRule> rules, BigDecimal amount) {
        return rules.stream()
                .filter(rule -> rule.getMaxAmount() == null || amount.compareTo(rule.getMaxAmount()) <= 0)
                .min(Comparator.comparing(FeeRule::getMaxAmount, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(FeeRule::getFeeValue)
                .orElseThrow(() -> new IllegalStateException("No fee tier covers the amount " + amount));
    }
}

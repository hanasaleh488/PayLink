package com.paylink.fees;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.paylink.fees.strategy.FixedFeeStrategy;
import com.paylink.fees.strategy.PercentageFeeStrategy;
import com.paylink.fees.strategy.TieredFeeStrategy;

class FeeStrategyTest {

    @Test
    void fixedFeeDoesNotDependOnTheAmount() {
        List<FeeRule> rules = List.of(rule(FeeType.FIXED, "2.50", null, null));

        assertEquals(egp("2.50"), new FixedFeeStrategy().calculate(rules, egp("5.00")));
        assertEquals(egp("2.50"), new FixedFeeStrategy().calculate(rules, egp("9999.99")));
    }

    @Test
    void percentageFeeHasAMinimumAndRoundsHalfUp() {
        List<FeeRule> rules = List.of(rule(FeeType.PERCENTAGE, "1.50", "1.00", null));
        PercentageFeeStrategy strategy = new PercentageFeeStrategy();

        assertEquals(egp("1.00"), strategy.calculate(rules, egp("10.00")));   // 0.15 is below the minimum
        assertEquals(egp("1.00"), strategy.calculate(rules, egp("66.66")));   // 0.9999 rounds to the minimum
        assertEquals(egp("1.50"), strategy.calculate(rules, egp("100.00")));
        assertEquals(egp("1.51"), strategy.calculate(rules, egp("100.34")));  // 1.5051
    }

    @Test
    void tierLimitBelongsToTheLowerTier() {
        // The open tier comes first on purpose: the order of the rows must not matter.
        List<FeeRule> rules = List.of(rule(FeeType.TIERED, "4.00", null, null), rule(FeeType.TIERED, "2.00", null, "200.00"));
        TieredFeeStrategy strategy = new TieredFeeStrategy();

        assertEquals(egp("2.00"), strategy.calculate(rules, egp("200.00")));
        assertEquals(egp("4.00"), strategy.calculate(rules, egp("200.01")));
        assertThrows(IllegalStateException.class, () -> strategy.calculate(rules.subList(1, 2), egp("200.01")));
    }

    private static FeeRule rule(FeeType type, String value, String minFee, String maxAmount) {
        return new FeeRule(1L, type, egp(value), minFee == null ? null : egp(minFee), maxAmount == null ? null : egp(maxAmount));
    }

    private static BigDecimal egp(String amount) {
        return new BigDecimal(amount);
    }
}

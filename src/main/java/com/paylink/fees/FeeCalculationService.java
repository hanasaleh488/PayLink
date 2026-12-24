package com.paylink.fees;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.paylink.fees.strategy.FeeStrategy;

@Service
public class FeeCalculationService {

    private static final BigDecimal NO_FEE = new BigDecimal("0.00");

    private final FeeRuleRepository feeRuleRepository;
    private final PromotionRepository promotionRepository;
    private final Clock clock;
    private final Map<FeeType, FeeStrategy> strategies = new EnumMap<>(FeeType.class);

    /** Spring passes every FeeStrategy bean, so a new strategy needs no change here. */
    public FeeCalculationService(FeeRuleRepository feeRuleRepository, PromotionRepository promotionRepository,
                                 List<FeeStrategy> strategies, Clock clock) {
        this.feeRuleRepository = feeRuleRepository;
        this.promotionRepository = promotionRepository;
        this.clock = clock;
        strategies.forEach(strategy -> this.strategies.put(strategy.type(), strategy));
    }

    public BigDecimal calculateFee(Long billerId, Long serviceId, BigDecimal amount) {
        LocalDate today = LocalDate.now(clock);
        if (promotionRepository.findByBillerId(billerId).stream().anyMatch(promotion -> promotion.covers(today))) {
            return NO_FEE;
        }

        List<FeeRule> rules = feeRuleRepository.findByServiceIdOrderByFeeRuleIdAsc(serviceId);
        if (rules.isEmpty()) {
            throw new IllegalStateException("No fee rule is configured for service " + serviceId);
        }
        return strategies.get(rules.get(0).getFeeType())
                .calculate(rules, amount)
                .setScale(2, RoundingMode.HALF_UP);
    }
}

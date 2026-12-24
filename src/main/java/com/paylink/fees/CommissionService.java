package com.paylink.fees;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.paylink.accounts.WalletService;
import com.paylink.settings.SettingKey;
import com.paylink.settings.SettingsService;

@Service
public class CommissionService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final CommissionRepository commissionRepository;
    private final SettingsService settings;
    private final WalletService walletService;
    private final Clock clock;

    public CommissionService(CommissionRepository commissionRepository, SettingsService settings,
                             WalletService walletService, Clock clock) {
        this.commissionRepository = commissionRepository;
        this.settings = settings;
        this.walletService = walletService;
        this.clock = clock;
    }

    /** Runs in the transaction that completes the payment, so both happen or neither does. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void creditAgent(Long paymentId, Long agentId, BigDecimal fee, String actor) {
        BigDecimal rate = settings.getDecimal(SettingKey.COMMISSION_PERCENT);
        BigDecimal amount = fee.multiply(rate).divide(HUNDRED, 2, RoundingMode.HALF_UP);

        commissionRepository.save(new Commission(paymentId, agentId, rate, amount, clock.instant()));
        walletService.payCommission(agentId, paymentId, amount, actor);
    }

    public List<Commission> getCommissions(Long agentId) {
        return commissionRepository.findByAgentIdOrderByCommissionIdDesc(agentId);
    }
}

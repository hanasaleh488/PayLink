package com.paylink.fraud;

import java.util.Optional;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(10)
public class BlockedAccountRule implements FraudRule {

    private final FraudBlockService blockService;

    public BlockedAccountRule(FraudBlockService blockService) {
        this.blockService = blockService;
    }

    @Override
    public Optional<String> check(FraudContext context) {
        return blockService.findActiveBlock(context.userId())
                .map(block -> "Your account is blocked"
                        + (block.getBlockedUntil() == null ? "" : " until " + block.getBlockedUntil())
                        + ". Reason: " + block.getReason());
    }
}

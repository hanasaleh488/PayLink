package com.paylink.fraud;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FraudCheckService {

    private final List<FraudRule> rules;

    /** Spring injects all rules sorted by @Order. A new rule only needs a new class. */
    public FraudCheckService(List<FraudRule> rules) {
        this.rules = rules;
    }

    /** Runs the chain. The first rule that objects ends it. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<String> findReasonToReject(FraudContext context) {
        for (FraudRule rule : rules) {
            Optional<String> reason = rule.check(context);
            if (reason.isPresent()) {
                return reason;
            }
        }
        return Optional.empty();
    }
}

package com.paylink.fraud;

import java.util.Optional;

/**
 * Chain of Responsibility: each rule may stop the payment or pass it on to the next one.
 * The @Order annotation on each class gives its place in the chain.
 */
public interface FraudRule {

    /** Returns the reason to reject the payment, or empty to continue with the next rule. */
    Optional<String> check(FraudContext context);
}

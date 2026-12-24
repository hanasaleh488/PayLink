# Design patterns

| Pattern | Problem it solves | Where |
|---|---|---|
| Adapter | Every biller has its own protocol, names, units and error codes | `integration/BillerAdapter` and the packages `electroco`, `aquaco`, `topupnet` |
| Factory | Payment Processing must not know which class belongs to which biller | `integration/BillerAdapterFactory` |
| Strategy | Four kinds of fee, and more to come | `fees/strategy/` |
| State | Only the transitions of section 2.5 may happen | `payment/state/` |
| Chain of Responsibility | Several independent checks, the first objection stops the payment | `fraud/FraudRule` and its four classes |
| Observer | Payments must not know who reacts to them | `messaging/DomainEventObserver`, `notification/NotificationObserver`, `reconciliation/ReconciliationObserver` |
| Command | Different kinds of work are repeated later by the same scheduler | `common/RetryCommand`, `payment/retry/`, `notification/SendNotificationCommand` |

The "before" code below is from our own earlier version. **To complete for each pattern:** the prompt your team used and your own critique in your own words. The critique points listed here are facts about the code that you can check and build on.

## Adapter and Factory

**Before:** the factory had one parameter and one `case` per biller, chosen by the protocol name.

```java
return switch (integrationType.toUpperCase()) {
    case "REST" -> electroCoAdapter;
    default -> throw new IllegalArgumentException("Unsupported integration type: " + integrationType);
};
```

**Problem:** TopUpNet also uses REST, so the protocol cannot identify the biller. Every new biller would change this class.

**After:** Spring injects all `BillerAdapter` beans as a list. Each adapter names its own biller code.

**Critique points**
- The old result had a boolean and a free text status. The new `BillerOutcome` separates REFUSED (safe to refund) from UNKNOWN and NOT_FOUND (not safe).
- The adapter throws a different exception when the connection was never opened, because only then a refund is safe.
- Risk: a biller in the catalog without an adapter. `PaymentService` checks this before any money moves.

## Strategy

**Before:** `FeeCalculationService` had an `if / else if` on the fee type, and tiers were rows with overlapping amount ranges.

```java
if ("FIXED".equalsIgnoreCase(rule.getFeeType())) {
    fee = rule.getFeeValue();
} else if ("PERCENTAGE".equalsIgnoreCase(rule.getFeeType())) {
    fee = amount.multiply(rule.getFeeValue()).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
} else { ... }
```

**After:** one class per fee type. The service only picks the strategy.

**Critique points**
- The promotion is *not* a strategy. It overrides every fee type of a biller, so it is a check before the strategy.
- For only two fee types the `if` would have been simpler. The pattern pays off because of the third type and the likely fourth.

## State

**Before:** the status was a `String`, and each method compared it with other strings.

```java
if (!"FUNDS_HELD".equalsIgnoreCase(currentStatus) && !"UNKNOWN".equalsIgnoreCase(currentStatus)) {
    throw new ResponseStatusException(HttpStatus.CONFLICT, ...);
}
payment.setStatus("COMPLETED");
```

**Problem:** SENT_TO_BILLER and REFUNDED did not exist, a failed payment ended in FAILED, and any code could call `setStatus`.

**After:** `Payment.apply(event)` is the only way to change the status. Each state class lists only what it allows.

**Critique points**
- The states do not move money. They only decide the next status, so they can be tested without a database.
- An enum with a transition table would be shorter. Classes were chosen because the brief suggests the pattern and because each state can be explained on its own.
- `PaymentStateTest` checks all 56 combinations of state and event.

## Chain of Responsibility

**Before:** `FraudCheckService.checkPayment` called three private methods and threw an exception.

**Problem:** a new rule changed the class, limits were constants in the code, and a rejected payment left no record.

**After:** each rule is a class with an `@Order`. The first rule that returns a reason ends the chain, and the payment is stored as REJECTED with that reason.

**Critique points**
- The order matters: a blocked account is checked first, so blocked attempts are not counted again.
- The velocity rule also *creates* a block. That is a side effect inside a check, accepted because the block belongs to the same decision.
- The rules ask the interface `PaymentActivity`, so the fraud module does not depend on Payment Processing.

## Observer

**Before:** a Spring event listener ran after the commit and sent the SMS directly.

**Problem:** if the application stopped between commit and sending, the message was lost. Three retries ran immediately one after the other.

**After:** events are stored with the payment (outbox) and delivered through `EventBus`. Observers accept duplicates.

**Critique points**
- More tables and more moving parts than a plain listener. The reason is hard case 5 and the required evolution to a broker.
- "At least once" means every observer needs protection against duplicates.

## Command

**Before:** retries were a `while` loop inside `NotificationService`. UNKNOWN payments were never asked again.

**After:** jobs create `RetryCommand` objects and `RetryCommandRunner` executes them. One failing command does not stop the others.

**Critique points**
- The commands are not stored. The database rows (`next_query_at`, `next_attempt_at`) are the memory, so a restart loses nothing.
- There is no undo, because money must be corrected with new ledger entries, not by undoing.

# ADR 2: Direct calls for money, events for everything that may wait

**Status:** accepted

## Context

A payment must not fail or become slow because the SMS provider is down (hard case 5). The brief also asks us to evolve Notifications and Reconciliation to an event-driven style.

## Options

| | Direct calls everywhere | Spring events in memory | Outbox table and RabbitMQ |
|---|---|---|---|
| SMS provider is down | Payment waits or fails | Payment is fine | Payment is fine |
| Application crashes right after the payment | Message lost | Message lost | Message is still in the outbox |
| Broker is down | Not needed | Not needed | Events wait in the outbox |
| Separate processes | No | No | Yes |
| Extra parts to run | None | None | RabbitMQ and two workers |

## Decision

- Payment Processing calls Wallet, Fees, Fraud and Biller Integration directly.
- For everything else it writes an event into `outbox_events`, in the same transaction as the payment.
- `OutboxRelay` sends these events through the interface `EventBus`. In Docker (`rabbit` profile) this is RabbitMQ, with one queue per consumer and a dead-letter queue. From Eclipse it is a call inside the process, so nobody needs a broker to develop.
- The notification worker and the reconciliation worker are the same image started with different settings.

## Consequences

- Events are delivered **at least once**, so every consumer must accept duplicates: a notification is unique per event and channel, and a settlement file is processed once.
- A message arrives a moment after the payment, not at the same time.
- We tested stopping the broker during a payment: the payment completed and the event was delivered after the broker came back.

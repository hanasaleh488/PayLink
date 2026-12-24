# ADR 1: Layered modular monolith first

**Status:** accepted

## Context

PayLink needs at least six modules. Holding money, charging it and recording it must succeed or fail together. The team is small and has a few weeks.

## Options

| | Modular monolith (layered) | Hexagonal modular monolith | Microservices from the start |
|---|---|---|---|
| Money consistency | One database transaction | One database transaction | Needs sagas between payment, wallet and fees |
| Effort | Low | Medium: ports and adapters for every module | High: many deployments, networks, contracts |
| Changing a biller | Easy if billers sit behind an interface | Easy | Easy |
| Scaling parts separately | Only the whole application | Only the whole application | Yes |

## Decision

A layered modular monolith: one package per module, each with controller, service, repository and entities. We take the port-and-adapter idea only where the outside world changes often: `BillerAdapter`, `NotificationChannel`, `EventBus` and `PaymentActivity`.

## Consequences

- One transaction covers payment, ledger, commission and audit record.
- Module borders are a convention. Java does not stop somebody from using another module's repository, so reviewers must check it.
- Notifications and Reconciliation could be moved out later without changing Payment Processing (ADR 2).

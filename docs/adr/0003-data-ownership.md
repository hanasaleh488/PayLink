# ADR 3: One database, one owner per table

**Status:** accepted

## Context

The workers run as separate processes and need data. Somebody must be responsible for each table.

## Options

| | Shared database, one owner per table | One database per service |
|---|---|---|
| Money and audit record in one transaction | Yes | Not possible across services |
| Independent schema changes | No, workers and API are released together | Yes |
| Effort | Low | High: copies of data, synchronisation |

## Decision

One PostgreSQL database. Only the owner writes to a table. Modules refer to each other by ID, never by a JPA relation, so a module cannot change another module's entity by accident.

| Owner | Tables |
|---|---|
| Accounts and Wallet | users, wallets, topups, ledger_entries |
| Biller Catalog | billers, services |
| Payment Processing | payments, payment_status_history, payment_attempts, refund_requests |
| Fees and Commissions | fee_rules, promotions, commissions |
| Fraud Checks | fraud_blocks |
| Notifications | notifications |
| Reconciliation | settlement_files, reconciliation_records |
| Messaging | outbox_events |
| Settings, Audit | system_settings, audit_log |

One exception: the daily report reads several tables with SQL. It never writes.

## Consequences

- The database is a single point of failure and must be backed up.
- If Notifications becomes a separate product one day, only its own table has to move, because its events already carry the data it needs. It would still need the customer's phone number, which it reads from Accounts today.

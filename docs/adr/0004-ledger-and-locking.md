# ADR 4: The ledger is the balance, and a row lock protects it

**Status:** accepted

## Context

The balance must never be negative and never be charged twice, even when requests arrive at the same moment (hard cases 1 and 4).

## Options

| | Balance column, overwritten | Balance column with version check | Ledger entries and row lock |
|---|---|---|---|
| Can the balance be explained later? | No | No | Yes, entry by entry |
| Two payments at once | Second write may win | One fails and must retry | Second one waits, then sees the new balance |
| Reading the balance | One row | One row | Sum of the wallet's entries |

## Decision

- Wallets have no balance column. Available and held balance are sums over `ledger_entries`.
- A payment first locks the wallet row (`SELECT ... FOR UPDATE`), then checks the key and the balance.
- Every movement has two sides that add up to zero, using PayLink's own wallets for cash received, money owed to billers and fee income.
- The database is the second line of defence: a unique index allows each entry type once per payment and wallet, and a trigger forbids changing or deleting entries.

## Consequences

- Payments from one wallet run one after the other. Payments from different wallets do not block each other.
- The sum gets slower for wallets with very many entries. If that happens, a daily closing balance per wallet would solve it.
- The lock is never held while a biller is called.

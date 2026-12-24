# PayLink: final report

> **To complete before you submit** (search for "TODO"): team members and roles, your own test run and load test numbers, screenshots of the pipeline, and lessons in your own words. Then export to PDF, at most 15 pages.

**Team:** TODO names, and who led requirements, quality and DevOps, and architecture in each phase
**Repository tag:** `final`

## 1. What PayLink does

Customers pay electricity, water and mobile bills from a wallet, or in cash at an agent. PayLink holds the money, asks the biller to take the payment, and charges the wallet only after the biller confirmed it. If the biller refuses, the money returns. If the biller does not answer, the money stays held until PayLink knows for sure.

## 2. Architecture

PayLink is a layered modular monolith in Java 17 and Spring Boot 4.2 with PostgreSQL. Notifications and Reconciliation run as separate worker processes and receive events through RabbitMQ.

| Module (package) | Responsibility | Public interface |
|---|---|---|
| `accounts` | Users, wallets, ledger, top-ups | `UserService`, `WalletService` |
| `catalog` | Billers and services | `BillerCatalogService` |
| `payment` | Life cycle, idempotency, recovery, refunds | `PaymentService` |
| `integration` | One adapter per biller | `BillerIntegrationService` |
| `fees` | Fees, promotions, commission | `FeeCalculationService`, `CommissionService` |
| `fraud` | Chain of checks, account blocks | `FraudCheckService`, `FraudBlockService` |
| `notification` | SMS, push, email with retry | `NotificationObserver` |
| `reconciliation` | Settlement files and difference reports | `SettlementIntakeService` |
| `messaging` | Outbox and event bus | `OutboxService` |
| `settings`, `audit`, `reporting`, `security`, `common` | Shared services | |

**One payment** consists of three short database transactions with the call to the biller in between, so no lock is held while PayLink waits (`docs/design/sequence-pay-bill.puml`).

**Four decisions** are recorded in `docs/adr/`: architecture style, communication, data ownership, and ledger with locking. The quality analysis is in `docs/quality-analysis.md`.

## 3. How money stays correct

1. The balance is never stored. It is the sum of ledger entries, which cannot be changed.
2. Every movement has two sides, so the whole ledger always adds up to zero.
3. A payment locks the wallet before it checks key and balance.
4. A unique index allows each kind of entry once per payment.
5. A payment without a clear answer is UNKNOWN and is never refunded without proof.
6. Each ledger entry writes its audit record in the same transaction.

## 4. Design patterns

Adapter, Factory, Strategy, State, Chain of Responsibility, Observer and Command. `docs/patterns.md` shows the code before, the reason and the critique for each.

## 5. Tests and coverage

| Hard case | Test |
|---|---|
| 1 Same payment sent twice | `HardCasesTest.samePaymentTwice` |
| 2 Biller answers too late | `HardCasesTest.billerIsTooSlow` |
| 3 AquaCo refuses | `HardCasesTest.aquaCoRefuses` |
| 4 Two payments, one balance | `HardCasesTest.twoPaymentsOneBalance` |
| 5 SMS provider is down | `HardCasesTest.smsProviderIsDown` |
| 6 Callback arrives twice | `HardCasesTest.callbackArrivesTwice` |
| 7 Settlement lists a failed payment | `HardCasesTest.settlementListsFailedPayment` |
| 8 New biller | `NewBillerTest.newBillerNeedsOnlyAnAdapter` |

| Measurement | Target | During development (see note) | Our own run |
|---|---|---|---|
| Tests | All pass | 63 of 63 | TODO |
| Line coverage, domain logic | 70% | 95.0% | TODO |
| Line coverage, whole project | | 91.5% | TODO |
| Payments per second for 1 minute | 100 | 100, all 6,000 completed | TODO |
| Response time, median / 95% | | 26 ms / 138 ms | TODO |
| Wallets with a wrong balance | 0 | 0 of 50 | TODO |

**Note.** The middle column was measured in the AI's test environment, where Hibernate and Flyway were replaced by small substitutes because the libraries could not be downloaded there. Everything else was real: Spring, PostgreSQL 16, RabbitMQ and HTTP. Use your own numbers in the report: `mvnw verify` and `java scripts/LoadTest.java`.

**TDD evidence:** TODO at least 3 features where your commit history shows the failing test first, then the code, then the cleanup.

## 6. Pipeline and deployment

Every push compiles, lints, tests, checks coverage, builds the images and starts the complete stack once. A push to `main` also deploys to our own machine, checks the health and goes back to the previous version if it is not healthy (`docs/pipeline.md`). The comparison with two cloud options is in `docs/deployment-comparison.md`.

TODO screenshot of a green pipeline and of a deployment

## 7. Change request: ElectroCo v2

New field names, piasters instead of pounds and signed requests were absorbed by one new adapter class and two configuration values. No other module changed (`docs/change-request-electroco-v2.md`).

## 8. Known limits

- NetCo is prepared in the catalog but has no adapter, because it is optional.
- Card payments, SMS and push are simulated.
- The database exists once. A real system needs a standby copy and backups.
- Contradicting answers are recorded and reported, but a person has to resolve them.

## 9. Lessons about AI

TODO where it helped, where it failed, with numbers from `docs/prompt-log.md`. The log already lists six real mistakes of the AI and how they were found: two by tests, three by the load test and one by reading the code again.

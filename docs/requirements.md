# PayLink requirements

## 1. The problem in our words

PayLink lets people pay electricity, water and mobile bills from a wallet, in the app or at an agent's shop. It holds customers' money, so correctness matters more than anything else: a customer must never be charged twice, and never be charged for a payment that the biller did not receive. The difficult part is that the billers are other companies' systems. They can be slow, refuse, answer twice, or not answer at all, and PayLink must do the right thing with the money in every case.

## 2. Stakeholders

| Stakeholder | What they need |
|---|---|
| Customer | Pay quickly, see what happened, never lose money |
| Agent | Pay for customers who bring cash, earn commission |
| Support employee | Find any payment, explain it, decide about refunds, review differences |
| Admin | Manage billers, fees and limits without a developer |
| Billers | Receive each payment once, get no unexplained differences |
| PayLink management | Fee income, easy addition of billers, no loss of trust |
| Regulator | Complete records of every money movement |

## 3. User stories

"GWT" gives the acceptance criterion as given / when / then. The last column names the test that checks it.

| ID | User story | GWT | Priority | Test |
|---|---|---|---|---|
| FR-1 | As a visitor I want to register, so that I get a wallet | **Given** an unused email, **when** I register, **then** I have a BASIC account and an empty wallet. A used email gives 409 | Must | `ApiTest.customerJourney` |
| FR-2 | As an admin I want to verify a customer, so that higher limits apply | **Given** a BASIC customer at the daily limit, **when** I verify the account, **then** the next payment is accepted | Should | `PaymentFlowTest.basicAccountMayPayExactly5000PerDay` |
| FR-3 | As a customer I want to see my balance and history | **Given** a payment that is being processed, **when** I open the wallet, **then** I see available and held money separately | Must | `ApiTest.customerJourney`, `HardCasesTest` case 2 |
| FR-4a | As a customer I want to top up by card | **Given** a valid card, **when** I top up 100 EGP twice with the same key, **then** I get 100 EGP once. A declined card adds nothing | Must | `WalletTest` |
| FR-4b | As an agent I want to top up a customer's wallet against cash | **Given** an agent with 300 EGP, **when** 200 EGP are moved to a customer, **then** the agent has 100 EGP. More than the balance is refused | Must | `WalletTest.agentCashTopUpMovesMoneyFromAgentToCustomer` |
| FR-5 | As PayLink I want every balance change in a ledger | **Given** any sequence of payments, **when** all ledger entries are added up, **then** the sum is zero, and entries cannot be changed | Must | `PaymentFlowTest`, `WalletTest.ledgerAndAuditLogCannotBeChanged` |
| FR-6 | As an admin I want to add, edit and disable billers and services | **Given** a disabled biller, **when** a customer pays, **then** the answer is 409 and no money moves | Must | `CatalogTest`, `ApiTest.adminManagesCatalogFeesAndReports` |
| FR-7 | As a customer I want to see the billers and what I must enter | **Given** the service list, **when** I choose electricity, **then** I am asked for a meter number, and a wrong format is refused | Must | `CatalogTest`, `ApiTest` |
| FR-8 | As a customer I want to see amount, fee and total first | **Given** a bill of 350.00, **when** I ask for it, **then** I see fee 2.50 and total 352.50 | Must | `ApiTest.customerJourney` |
| FR-9 | As a customer I want to pay from my wallet | **Given** enough money, **when** the biller confirms, **then** the payment is COMPLETED and the total is charged | Must | `PaymentFlowTest.successfulPaymentIsChargedAndBalanced` |
| FR-10 | As a customer I want a repeated request to be harmless | **Given** a payment with key K, **when** K is sent again, **then** I get the first payment back. K with another amount gives 409 | Must | `HardCasesTest` case 1 |
| FR-11 | As PayLink I want only the allowed state changes | **Given** any state, **when** an event is not in the table of section 2.5, **then** it is refused | Must | `PaymentStateTest` |
| FR-12 | As a customer I want my money back when a payment fails | **Given** held money, **when** the biller refuses, **then** the hold is released | Must | `HardCasesTest` case 3 |
| FR-13 | As a customer I want unclear payments to be cleared up | **Given** no answer in 10 s, **when** 1, 5 and 15 minutes pass, **then** the biller is asked again each time, and the money stays held | Must | `HardCasesTest` case 2, `PaymentFlowTest.unknown...` |
| FR-14 | As TopUpNet I want to report the result later | **Given** an accepted top-up, **when** the callback comes twice, **then** the payment completes once. A wrong signature gives 401 | Must | `HardCasesTest` case 6, `ApiTest` |
| FR-15 | As PayLink I want billers with different protocols | **Given** ElectroCo (JSON), AquaCo (XML) and TopUpNet (asynchronous), **when** each is paid, **then** the rest of the system sees the same kind of result | Must | `BillerAdaptersTest` |
| FR-16 | As PayLink I want the agreed fees | **Given** the rules of section 2.6, **when** a fee is calculated, **then** fixed, percentage, tiered and promotion fees are exact | Must | `FeeStrategyTest`, `FeeAdministrationTest` |
| FR-17 | As an agent I want to pay for a customer and earn commission | **Given** a completed payment with fee 2.50, **when** it completes, **then** my wallet receives 1.00 | Should | `PaymentFlowTest.agentPaysFromOwnWalletAndEarnsCommission` |
| FR-18 | As PayLink I want limits | **Given** the limits, **when** an amount is outside them, **then** the payment is REJECTED and the reason names the limit | Must | `PaymentFlowTest.rejectsAmountsOutsideTheLimits` |
| FR-19 | As PayLink I want to stop suspicious bursts | **Given** 5 payments in 60 s, **when** a sixth comes, **then** the account is blocked for 10 minutes | Should | `PaymentFlowTest.sixthPayment...` |
| FR-20 | As support I want to find a payment by reference | **Given** a reference, **when** I search, **then** I see every status change and every biller answer | Must | `ApiTest.agentAndSupportJourney` |
| FR-21 | As support I want to block and unblock an account | **Given** a blocked account, **when** the customer pays, **then** the payment is rejected with the reason | Should | `PaymentFlowTest.supportCanBlockAndUnblock` |
| FR-22 | As a customer I want an SMS and a push message | **Given** a completed or failed payment, **when** the event is processed, **then** both messages are sent, with the reason if it failed | Must | `HardCasesTest` case 3, `OutboxTest` |
| FR-23 | As PayLink I want failed messages to be retried | **Given** a dead SMS provider, **when** 3 retries failed, **then** the message is UNDELIVERED and the payment is still COMPLETED | Should | `HardCasesTest` case 5 |
| FR-24 | As an admin I want to change fees and limits at runtime | **Given** a running system, **when** I change a value, **then** the next payment uses it | Should | `FeeAdministrationTest`, `ApiTest` |
| FR-25 | As a regulator I want an audit log | **Given** any money movement or admin action, **when** it happens, **then** the log says who, when and why | Must | `PaymentFlowTest.assertBooksAreBalanced`, `ApiTest` |
| FR-26 | As support I want a daily reconciliation report | **Given** a settlement file, **when** it is processed, **then** every difference is listed | Should | `ReconciliationTest`, `HardCasesTest` case 7 |
| FR-27 | As a customer I want to request a refund of a completed payment | **Given** a request, **when** support approves it, **then** the money returns once | Could | `PaymentFlowTest.approvedRefundReturnsTheMoneyOnce` |
| FR-28 | As an admin I want daily totals | **Given** today's payments, **when** I open the report, **then** I see payments, fees, commissions and failures per biller | Could | `ApiTest.adminManagesCatalogFeesAndReports` |

## 4. Non-functional requirements

| ID | Quality | Target | How it is measured |
|---|---|---|---|
| NFR-1 | Correctness | 0 double charges, 0 negative balances | `HardCasesTest` cases 1 and 4 with parallel threads |
| NFR-2 | Performance | 100 payments per second for 1 minute | `scripts/LoadTest.java` |
| NFR-3 | Resilience | An outage of one biller does not stop the others | `outageOfOneBillerDoesNotAffectTheOthers`, `tooManyWaitingCallsAreRefusedWithoutSending` |
| NFR-4 | Modifiability | A new biller touches only the integration module and configuration | `NewBillerTest` |
| NFR-5 | Auditability | 100% of ledger entries have an audit record | SQL check in `assertBooksAreBalanced` |
| NFR-6 | Testability | At least 70% line coverage on domain logic | JaCoCo rule, fails the pipeline |
| NFR-7 | Security | Passwords hashed, roles checked on every endpoint, callbacks signed | `ApiTest.rolesAreEnforced`, `topUpNetCallbackNeedsAValidSignature` |

## 5. Ambiguities and decisions

| # | Question | Decision | Reason |
|---|---|---|---|
| 1 | Does the daily limit include the fee? | No, only bill amounts | A basic customer can then pay exactly 5,000 EGP of bills |
| 2 | Which payments count towards the daily limit? | All except REJECTED, FAILED and REFUNDED | No money was spent on those |
| 3 | Whose wallet pays when an agent pays? | The agent's | The customer hands over cash. Otherwise an agent could empty a customer's wallet knowing only the email |
| 4 | COMPLETED is final, but FR-27 asks for refunds | The payment stays COMPLETED; the refund is a separate request with its own ledger entries | Keeps the table in section 2.5 exact |
| 5 | A re-query answers "unknown payment". Is that a refusal? | No, the payment stays UNKNOWN until reconciliation | The request could still be on its way |
| 6 | The connection to the biller could not be opened | Failed, money returned | The request certainly did not arrive |
| 7 | HTTP 500 from a biller | UNKNOWN | It may have taken the payment before the error |
| 8 | Are the retry times counted from each other or from the timeout? | From each other: 1, then 5, then 15 minutes | Gives the biller more time |
| 9 | A payment just before midnight is not in the file | It is decided with the next day's file | The biller may have booked it after midnight |
| 10 | Is commission taken back after a refund? | No | The agent did the work |
| 11 | When does TopUpNet's missing callback become UNKNOWN? | After 10 minutes (setting) | The brief says the callback comes "minutes later" |
| 12 | What is a business day? | A calendar day in Cairo | Customers and billers are in Egypt |

## 6. Out of scope

NetCo's batch integration is optional in the brief and is not built. The biller, its service and its tiered fee are already in the catalog, but disabled. Real card payments and real SMS are simulated.

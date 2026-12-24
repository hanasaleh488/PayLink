# PayLink – AI Prompt Log

This document records how AI tools were used during the development of PayLink, including the prompts, suggestions, corrections, and decisions made by the team.

The team did not accept all AI-generated suggestions automatically. Suggestions were reviewed against the project architecture, implementation requirements, and test results.

## 1. Phase 1 – Requirements and Design

| Date | Author | Stage | Tool and Model | Prompt | Summary of Answer | Verdict and Reason |
|---|---|---|---|---|---|---|
| 2026-12-10 | Hana Alaaeldin Saleh | Design | ChatGPT – GPT-6 | "How can we design a bill payment system that supports multiple billers without tightly coupling the payment logic to external APIs?" | Suggested using an adapter-based integration structure. | Accepted as a suitable approach for separating biller integrations from the main payment logic. |
| 2026-12-11 | Ahmed Hamdy Kamal | Design | ChatGPT – GPT-6 | "Suggest a suitable architecture for a backend bill payment platform using Spring Boot and PostgreSQL." | Suggested a modular backend architecture with separate responsibilities. | Accepted after reviewing the proposed module boundaries. |
| 2026-12-12 | Hana Alaaeldin Saleh | Design | ChatGPT – GPT-6 | "How should we handle a payment when the external biller does not respond?" | Suggested treating the payment as failed immediately. | Rejected: an external timeout does not necessarily mean the payment failed. The system needs an UNKNOWN state and reconciliation before deciding whether to refund. |
| 2026-12-14 | Ahmed Hamdy Kamal | Design | ChatGPT – GPT-6 | "Which design patterns can help us implement different biller integrations and payment processing?" | Suggested Adapter, Factory, Strategy, State, and other patterns. | Accepted after checking that each pattern had a clear responsibility in the system. |
| 2026-12-15 | Hana Alaaeldin Saleh | Design | ChatGPT – GPT-6 | "How can we calculate wallet balances from transaction records?" | Suggested using SQL aggregation with SUM and COALESCE. | Fixed after testing revealed an incorrect empty-balance format. |

## 2. Phase 2 – Implementation and Testing

| Date | Author | Stage | Tool and Model | Prompt | Summary of Answer | Verdict and Reason |
|---|---|---|---|---|---|---|
| 2026-12-16 | Ahmed Hamdy Kamal | Implementation | ChatGPT – GPT-6 | "How can we add a new biller to PayLink while keeping the existing payment module unchanged?" | Initially suggested adding company-specific conditions inside PaymentService. | Rejected because it would increase coupling and require changing the main payment logic whenever a new biller is added. |
| 2026-12-16 | Ahmed Hamdy Kamal | Implementation | ChatGPT – GPT-6 | "Improve the previous solution. Follow the Adapter Design Pattern. The new company must implement BillerAdapter, and PaymentService and the other modules must remain unchanged." | Suggested creating a new adapter and registering it through BillerAdapterFactory. | Accepted because it follows the existing architecture and keeps biller-specific logic isolated. |
| 2026-12-17 | Hana Alaaeldin Saleh | Implementation | Claude – Opus 5.6 | "Can you complete the project to the end? And I'm using Eclipse Java 17." The project and brief were attached. | Suggested restructuring the code into modules and implementing missing parts. | Requires manual review against the final source code and project requirements before full acceptance. |
| 2026-12-18 | Hana Alaaeldin Saleh | Testing | ChatGPT – GPT-6 | "Review the wallet balance calculation and identify possible edge cases when there are no ledger entries." | Suggested using COALESCE(SUM(...), 0) in the SQL query. | Fixed after two tests failed because the expected empty balance was 0.00. |
| 2026-12-19 | Ahmed Hamdy Kamal | Testing | ChatGPT – GPT-6 | "What should we verify when testing a successful bill payment through a mock biller?" | Suggested checking the payment response, wallet balance, transaction history, and notification. | Accepted as a useful manual testing checklist. |

## 3. Important AI Suggestions That Were Rejected or Fixed

### 3.1. Adding a New Biller – Architecture Improvement

Initially, we asked the AI to add a new biller company to PayLink.

The first suggestion was to add company-specific conditions directly inside `PaymentService`.

This was not the best solution because every time we add a new company, we would need to modify the main payment logic.

We improved the prompt by specifying that we wanted to follow the **Adapter Design Pattern**, and that the new company must implement `BillerAdapter` without changing `PaymentService` or the other modules.

The improved suggestion was to create a new adapter and register it through `BillerAdapterFactory`.

**What we learned:**

The more context and architectural constraints we provide in a prompt, the closer the AI-generated solution gets to the architecture we actually need.

### 3.2. Incorrect Empty Wallet Balance

The AI generated an SQL query to calculate the wallet balance using:

```sql
COALESCE(SUM(...), 0)
```

However, the tests expected an empty wallet balance to return `0.00`. This caused two tests to fail.

After reviewing the implementation, the query was corrected in:

- `LedgerEntryRepository`
- `PaymentRepository`

The default value was changed to `0.00`.

**What we learned:**

AI-generated code must be reviewed and tested before being accepted. Even a small formatting or data representation detail can cause test failures.

### 3.3. Payment Timeout Handling

An immediate failure response was not appropriate when an external biller did not respond.

We needed to distinguish between a confirmed failure and an unknown payment result.

The payment flow was designed to support an UNKNOWN state and reconciliation.

**What we learned:**

Distributed systems require careful handling of uncertain results. A timeout does not always mean that the external operation failed.

### 3.4. Suggested Changes to Core Payment Logic

The initial biller integration suggestion placed company-specific conditions inside `PaymentService`.

We rejected this approach and refined the prompt to require an independent adapter.

**What we learned:**

A technically working solution is not necessarily a maintainable architectural solution.

### 3.5. Automated Test Verification

AI suggestions were not considered sufficient evidence that a feature worked correctly.

We used test execution and manual API checks to verify important operations such as registration, wallet top-up, bill inquiry, payment, and notifications.

**What we learned:**

Testing the actual implementation is essential, especially for financial operations where incorrect balances or duplicate transactions can cause serious problems.

## 4. General Lessons Learned

During the project, we learned that AI tools can accelerate development, explain unfamiliar concepts, suggest implementation approaches, and help investigate errors.

However, AI-generated solutions may contain incorrect assumptions or may not fully respect the existing architecture.

Our main lessons were:

1. Provide clear project context and constraints in every important prompt.
2. Review AI-generated code before integrating it.
3. Use automated tests to validate suggested implementations.
4. Reject solutions that introduce unnecessary coupling.
5. Pay special attention to financial correctness and transaction consistency.
6. Never treat an AI-generated answer as proof that a feature works correctly.

AI was used as a development assistant, while the final technical decisions remained the responsibility of the team.

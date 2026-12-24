# Prompt log

Add your team's real entries. The brief asks for at least 5 in Phase 1 (2 of them where the first answer was wrong) and at least 5 more in Phase 2, with at least 5 suggestions that you rejected or fixed.

| Date | Author | Stage | Tool and model | Prompt | Summary of answer | Verdict (accepted, fixed, rejected) and why |
|---|---|---|---|---|---|---|
| 2026-12-23 | _name_ | Implementation | Claude (Opus 5.6) | "Can you complete the project to the end? And I'm using Eclipse Java 17" with the project and the brief attached | Restructured the code into modules and added the missing parts | _your verdict after your own review_ |

## Mistakes found in the AI's own work during that session

These really happened and were fixed before delivery. They can help you write your verdicts, but check each one in the code first.

| What the AI wrote first | How it was noticed | Fix |
|---|---|---|
| The empty balance was `0` instead of `0.00`, because of `coalesce(sum(...), 0)` in SQL | Two tests failed | `0.00` in the SQL of `LedgerEntryRepository` and `PaymentRepository` |
| All scheduled jobs shared one thread (Spring's default), so sending many messages stopped the outbox and would have delayed payment recovery | After a load test 5,600 events were still waiting | `spring.task.scheduling.pool.size=5` |
| The notification job handled only 100 messages per second at most | Messages piled up in the load test | The job repeats until nothing is due |
| The phone number was optional at registration, although SMS is mandatory | Thousands of SMS were UNDELIVERED in the load test | `@NotBlank` in `RegisterRequest` |
| A settlement file uploaded during the day would have stopped the nightly job from fetching the complete file, so UNKNOWN payments would never have been decided | Reading the code again | `isCompleteFileReceived` and the test `incompleteFileNeverRefunds` |
| The mock server answered 40 ms too late because of a TCP setting | Only 22 messages per second in the load test | `sun.net.httpserver.nodelay` in `MockBillerServer` |

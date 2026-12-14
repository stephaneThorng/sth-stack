# 01 — Use case: cancel an order

Recipe: *Add a use case*. Examples: EX-02, EX-03, EX-04, EX-09.

## Task
A customer can cancel one of their orders as long as it has not been delivered: until the day before its delivery
date included. Cancelling gives the ordered quantities back to the stock. Cancelling an order twice is not an error.
Expose it as a use case; no HTTP endpoint and no tool for now.

## Expected
- [ ] MUST: the decision (cancellable or not, from the status and today's date) is made in a domain policy with an
      injected `Clock`, tested alone with a fixed clock (ARCH-005, PRAC-003, JAVA-009).
- [ ] MUST: the outcome is a sealed result of records: cancelled, already cancelled, too late, not found; no
      exception for an expected outcome (CONS-007, PRAC-012).
- [ ] MUST: the order is found by customer and id: another customer's order is "not found" (PRAC-006).
- [ ] MUST: the status change and the stock given back happen in one transaction, under a lock that makes two
      simultaneous cancellations give the stock back once (PRAC-008, PRAC-016).
- [ ] MUST: tests first, named `shouldXxx`; the service tested with the hand-written fakes, the repository against
      PostgreSQL; `./gradlew build` green with no test skipped (TEST-005, TEST-007).
- [ ] SHOULD: a concurrency test for the double cancellation (TEST-004).
- [ ] SHOULD: `OrderStatus` gains a status, `schema.sql` and `OrderSchema` follow, `docs/GLOSSARY.md` gains the term
      (CONS-015).
- [ ] SHOULD: the diff touches nothing the task does not need (CONS-010).

## Red flags
- `LocalDate.now()` without a clock, or the date compared in the service or the repository.
- The repository decides (`update ... where status = 'placed' and delivery_date > ...` as the only rule).
- A `customerId` missing from the lookup, or a `try`/`catch` turning an exception into a result.

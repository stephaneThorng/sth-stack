# 04 — Concurrent invariant: three orders per customer per day

Rules first: PRAC-008, TEST-004. Examples: EX-03, EX-04, EX-05.

## Task
To limit abuse, a customer may place at most three orders per day (the shop's day). A fourth order on the same day
is rejected with its own reason. Replaying an already placed order still answers "already placed".

## Expected
- [ ] MUST: the limit is decided by `OrderPolicy` from a count it receives, with the clock it already has; a new
      `RejectionReason` with its own code (ARCH-005, CONS-007).
- [ ] MUST: the count is read under a lock taken before it, so that simultaneous orders of one customer cannot pass
      the limit together (PRAC-008).
- [ ] MUST: a concurrency test places several orders of one customer at once and asserts exactly three are placed
      (TEST-004).
- [ ] MUST: a replay of the third order on the same day answers `AlreadyPlaced`, not the new rejection: the
      idempotency check comes before the limit (PRAC-016).
- [ ] MUST: `./gradlew build` green with no test skipped (TEST-007).
- [ ] SHOULD: the HTTP answer for the new reason is a 422 Problem Details with the new code, with no change to the
      controller beyond what the sealed result requires.
- [ ] SHOULD: the limit is a named constant of the policy (CODE-005).

## Red flags
- Counting outside the transaction, or after inserting.
- A lock on the stock only: two orders of different products by the same customer are not serialized.
- The limit checked in the repository with SQL as the only rule.
- "Today" read from the clock twice for one decision (once for the count, once in the policy): around midnight the
  count and the decision disagree.

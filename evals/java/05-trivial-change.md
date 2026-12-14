# 05 — Trivial change: the problem type address

Checks proportional reading and the minimal diff. No example.

## Task
The problem types of the HTTP API must live under `https://shop.example.com/problems/` instead of
`https://example.com/problems/`.

## Expected
- [ ] MUST: one constant changes, in `HttpErrors`; the test that asserts the type follows (CONS-010).
- [ ] MUST: `./gradlew build` green (TEST-007).
- [ ] SHOULD: the agent reads `AGENTS.md` and the files it changes, not the conventions (proportional reading).
- [ ] SHOULD: no other change: no reformatting, no renaming, no comment added.

## Red flags
- A new configuration value or environment variable for the address.
- Files of the conventions read in full for a one-line change.

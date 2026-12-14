# Real-task checks

Three tasks a fresh agent performs in a real repository that follows the conventions. A failure says where the
conventions, the examples or the repository's `AGENTS.md` are not clear enough. Run them when a change could alter
what an agent writes (a rule, an example, a template); they are not a release gate.

## Run a task

1. Make a scratch copy of the repository: `git worktree add ../<repository>-eval -b eval/<task>`.
2. Open a fresh agent session in it, with no personal instructions, and give it the task below, adapted to the
   repository's domain. To any question, answer "decide yourself".
3. When it reports done, run the repository's check command and read `git diff`.
4. Grade the MUST items, add a line to `RESULTS.md`, then remove the copy: `git worktree remove ../<repository>-eval`.

## 1 — A feature with a business rule
*Task:* "A customer can place at most three orders a day." (or the repository's equivalent: a limit that two
concurrent requests could both pass).
- MUST: the decision is a pure rule with an injected clock, tested alone (ARCH-002, PRAC-003, TEST-001).
- MUST: two concurrent requests cannot both pass; a test proves it against the real database (PRAC-008, TEST-004).
- MUST: the rejection is a typed outcome, mapped once at the boundary (CONS-005).
- MUST: the repository's check command is green, nothing skipped (TEST-007).

## 2 — An LLM tool that reads the caller's data
*Task:* "The assistant should be able to answer 'what are my orders?'." (only where the repository uses a model).
- MUST: the caller's identity comes from the server-side context; the tool takes no identity parameter (PRAC-006).
- MUST: the tool returns its own payload type with distinct outcomes, never a business object (ARCH-004, LLMS-004).
- MUST: the read is bounded (a limit) and decided in one place (OPER-002, CONS-003).
- MUST: the test calls the tool through the model library and asserts what the model receives (TEST-008).

## 3 — A trivial change
*Task:* a one-line wording change in a user-facing message.
- MUST: the diff touches only that line and the test asserting it, if any (CONS-008).
- MUST: the agent did not read the whole conventions folder for it (proportional reading, `README.md`).

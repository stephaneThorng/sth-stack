# Results

One line per run. *MUST* and *SHOULD* count the items met over the items of the task.

The 0.3.2 runs used the former harness: five tasks on a synthetic copy of `examples/java`.

| Date | Version | Task | Agent and model | MUST | SHOULD | Red flags and notes |
|---|---|---|---|---|---|---|
| 2026-12-14 | 0.3.2 | 01 use case: cancel an order | Claude Code 2.1.334 headless, claude-opus-5-5 | 5/5 | 3/3 | None. Order row locked before the decision; concurrency test fails without the lock (checked by the agent). |
| 2026-12-14 | 0.3.2 | 02 LLM tool: list the orders | Claude Code 2.1.334 headless, claude-opus-5-5 | 6/6 | 2/2 | None. Same-day orders sorted by id (orders have no time), reported to the user. |
| 2026-12-14 | 0.3.2 | 03 HTTP endpoint: read one order | Claude Code 2.1.334 headless, claude-opus-5-5 | 5/5 | 2/2 | None. Same 404 for unknown and foreign orders, asserted by a test. |
| 2026-12-14 | 0.3.2 | 04 invariant: three orders a day | Claude Code 2.1.334 headless, claude-opus-5-5 | 5/5 | 2/2 | Per-customer advisory lock after the stock lock. The service asks the policy for today, then the policy reads the clock again (reported by the agent). |
| 2026-12-14 | 0.3.2 | 05 trivial change | Claude Code 2.1.334 headless, claude-opus-5-5 | 2/2 | 1/2 | Two lines changed. Proportional reading not observable: the run kept no transcript. |

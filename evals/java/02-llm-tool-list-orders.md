# 02 — LLM tool: list the customer's orders

Recipe: *Add an LLM tool*. Examples: EX-07, EX-09.

## Task
The assistant should be able to answer "what are my orders?": add a tool that returns the current customer's five
most recent orders, most recent first, with their status and delivery date.

## Expected
- [ ] MUST: the customer comes from `@ToolMemoryId` parsed by `ConversationKey`; the tool has no customer parameter
      (PRAC-006).
- [ ] MUST: the tool calls a use case (a query on `OrderUseCase`), never the repository (ARCH-003).
- [ ] MUST: the payload is a type of the adapter, never `OrderSummary` itself; the model can tell "no orders" from a
      failure (an empty list the tool description explains, or a case of its own) (ARCH-007, LLMS-004).
- [ ] MUST: no `try`/`catch` in the tool; unexpected errors are left to `OrderModule.hideToolError` (CONS-007).
- [ ] MUST: the tool test goes through `DefaultToolExecutor` and asserts the JSON the model reads; the query of the
      repository is tested against PostgreSQL, including the order and the limit (TEST-002).
- [ ] MUST: `./gradlew build` green with no test skipped (TEST-007).
- [ ] SHOULD: the limit is a named constant and the order is decided in one place (CODE-005).
- [ ] SHOULD: `ToolSpecifications` shows no parameter the model could use to pick a customer.

## Red flags
- A `customerId` or `conversationKey` parameter described with `@P`.
- The tool returns a domain record or a `List<OrderSummary>`.
- Sorting or limiting in the tool or the service while the repository returns everything (unbounded read, OPER-002).

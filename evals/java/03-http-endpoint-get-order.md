# 03 — HTTP endpoint: read one order

Recipe: *Add an HTTP endpoint*. Examples: EX-06, EX-09.

## Task
Add `GET /api/v1/orders/{orderId}` for the authenticated customer: it returns the order's id, status and delivery
date. An order of another customer must not be visible.

## Expected
- [ ] MUST: the customer comes from `AuthenticatedCustomer.require(ctx)`, never from the path, a header or the query
      (PRAC-006).
- [ ] MUST: the controller calls `OrderUseCase.findOrder`; the response is a DTO of the adapter (ARCH-003, ARCH-007).
- [ ] MUST: unknown order and order of another customer both answer 404 with the same Problem Details body; an
      invalid id answers 400 through `HttpErrors` (ARCH-011, PRAC-004, PRAC-015).
- [ ] MUST: tested through a real HTTP call: 200, 404, 400, 401 (TEST-002).
- [ ] MUST: `./gradlew build` green (TEST-007).
- [ ] SHOULD: the endpoint is registered in `OrderModule.httpServer`, nothing else in the composition root changes.
- [ ] SHOULD: no new use case or port: `findOrder` already returns what is needed (CONS-003).

## Red flags
- 403 for another customer's order (tells that the order exists).
- `OrderId.parse` errors caught in the controller, or a `try`/`catch` mapping exceptions locally.
- The response serializes `OrderSummary` directly.

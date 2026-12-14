# Glossary

The domain vocabulary of this repository (CONS-015). Code uses these terms and no synonym. Add a term in the same
change that introduces the concept.

| Term | Meaning | In the code |
|---|---|---|
| Customer | The authenticated person who places orders and talks to the assistant | `CustomerId` |
| Order | A customer's request to buy products, placed once per idempotency key | `OrderId`, `NewOrder`, `OrderSummary` |
| Order line | One product of an order and its quantity; one line per product | `OrderLine` |
| Idempotency key | Chosen by the client: the same key sent twice by the same customer means the same order | `IdempotencyKey` |
| Stock | The quantity of each product that can still be ordered | `StockSnapshot`, table `stock` |
| Closed day | A day the shop accepts no order | `StockSnapshot.closedDays`, table `closed_days` |
| Delivery date | The day an order is delivered: two days after the order date | `OrderSummary.deliveryDate` |
| Order status | Where an order stands | `OrderStatus` |
| Rejection reason | Why an order was refused | `RejectionReason` |

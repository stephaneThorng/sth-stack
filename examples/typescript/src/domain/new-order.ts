import type { CustomerId } from './customer-id.js';
import type { IdempotencyKey } from './idempotency-key.js';
import type { OrderId } from './order-id.js';
import type { OrderLine } from './order-line.js';

/** An order the policy accepted, ready to be stored. */
export interface NewOrder {
  readonly id: OrderId;
  readonly customerId: CustomerId;
  readonly idempotencyKey: IdempotencyKey;
  readonly lines: readonly OrderLine[];
  readonly orderDate: Temporal.PlainDate;
  readonly deliveryDate: Temporal.PlainDate;
}

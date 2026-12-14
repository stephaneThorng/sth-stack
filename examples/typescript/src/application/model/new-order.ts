import type { CustomerId } from '../../domain/customer-id.js';
import type { IdempotencyKey } from '../../domain/idempotency-key.js';
import type { OrderId } from '../../domain/order-id.js';
import type { OrderLine } from '../../domain/order-line.js';

/** An order the policy accepted, ready to be stored. */
export interface NewOrder {
  readonly id: OrderId;
  readonly customerId: CustomerId;
  readonly idempotencyKey: IdempotencyKey;
  readonly lines: readonly OrderLine[];
  readonly orderDate: Temporal.PlainDate;
  readonly deliveryDate: Temporal.PlainDate;
}

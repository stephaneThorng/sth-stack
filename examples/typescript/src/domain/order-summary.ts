import type { OrderId } from './order-id.js';
import type { OrderStatus } from './order-status.js';

/** What a customer may know about one of their orders. */
export interface OrderSummary {
  readonly id: OrderId;
  readonly status: OrderStatus;
  readonly deliveryDate: Temporal.PlainDate;
}

import type { OrderId } from '../../domain/order-id.js';
import type { OrderStatus } from '../../domain/order-status.js';

/** What a customer may know about one of their orders. */
export interface OrderSummary {
  readonly id: OrderId;
  readonly status: OrderStatus;
  readonly deliveryDate: Temporal.PlainDate;
}

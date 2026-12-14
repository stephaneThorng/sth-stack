import type { OrderSummary } from '../../../application/model/order-summary.js';

/** What the model reads: owned by the adapter, never a domain object. Each outcome is named (LLMS-004). */
export type OrderStatusPayload =
  | { readonly outcome: 'found'; readonly orderNumber: string; readonly status: string; readonly deliveryDate: string }
  | { readonly outcome: 'not_found'; readonly orderNumber: string }
  | { readonly outcome: 'invalid_order_number'; readonly orderNumber: string };

export function foundPayload(order: OrderSummary): OrderStatusPayload {
  return { outcome: 'found', orderNumber: order.id, status: order.status, deliveryDate: order.deliveryDate.toString() };
}

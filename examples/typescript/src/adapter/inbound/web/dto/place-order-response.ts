import type { OrderId } from '../../../../domain/order-id.js';

export interface PlaceOrderResponse {
  readonly orderId: string;
}

export function placeOrderResponse(orderId: OrderId): PlaceOrderResponse {
  return { orderId };
}

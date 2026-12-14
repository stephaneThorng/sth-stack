import type { CustomerId } from '../../domain/customer-id.js';
import type { IdempotencyKey } from '../../domain/idempotency-key.js';
import { InvalidValueError } from '../../domain/invalid-value-error.js';
import type { OrderId } from '../../domain/order-id.js';
import type { OrderLine } from '../../domain/order-line.js';
import type { OrderSummary } from '../../domain/order-summary.js';
import type { RejectionReason } from '../../domain/rejection-reason.js';

export interface OrderUseCase {
  /** Idempotent per customer: replaying a command returns already_placed with the first order's id. */
  placeOrder(command: PlaceOrderCommand): Promise<PlaceOrderResult>;

  /** Finds an order only for the customer who placed it. */
  findOrder(query: OrderQuery): Promise<OrderSummary | undefined>;
}

export interface PlaceOrderCommand {
  readonly customerId: CustomerId;
  readonly idempotencyKey: IdempotencyKey;
  readonly lines: readonly OrderLine[];
}

export interface OrderQuery {
  readonly customerId: CustomerId;
  readonly orderId: OrderId;
}

export type PlaceOrderResult =
  | { readonly kind: 'placed'; readonly orderId: OrderId }
  | { readonly kind: 'already_placed'; readonly orderId: OrderId }
  | { readonly kind: 'rejected'; readonly reason: RejectionReason };

/** @throws InvalidValueError when there is no line, or two lines for one product */
export function placeOrderCommand(
  customerId: CustomerId,
  idempotencyKey: IdempotencyKey,
  lines: readonly OrderLine[],
): PlaceOrderCommand {
  if (lines.length === 0) {
    throw new InvalidValueError('an order needs at least one line');
  }
  if (new Set(lines.map((line) => line.productId)).size < lines.length) {
    throw new InvalidValueError('an order has one line per product');
  }
  return { customerId, idempotencyKey, lines: [...lines] };
}

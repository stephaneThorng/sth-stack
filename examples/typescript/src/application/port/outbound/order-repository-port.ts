import type { CustomerId } from '../../../domain/customer-id.js';
import type { IdempotencyKey } from '../../../domain/idempotency-key.js';
import type { NewOrder } from '../../../domain/new-order.js';
import type { OrderId } from '../../../domain/order-id.js';
import type { OrderLine } from '../../../domain/order-line.js';
import type { OrderSummary } from '../../../domain/order-summary.js';
import type { StockSnapshot } from '../../../domain/stock-snapshot.js';

/** Order storage. Holds no business rule: decisions belong to OrderPolicy. */
export interface OrderRepositoryPort {
  findByIdempotencyKey(customerId: CustomerId, key: IdempotencyKey): Promise<OrderId | undefined>;

  /** Locks the stock of these products until the current transaction ends, then reads it with the closed days. */
  lockStock(lines: readonly OrderLine[]): Promise<StockSnapshot>;

  /** Stores the order and its lines, and takes their quantities out of the stock. */
  insert(order: NewOrder): Promise<void>;

  find(customerId: CustomerId, orderId: OrderId): Promise<OrderSummary | undefined>;
}

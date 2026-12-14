import type { OrderRepositoryPort } from '../../src/application/port/outbound/order-repository-port.js';
import type { CustomerId } from '../../src/domain/customer-id.js';
import type { IdempotencyKey } from '../../src/domain/idempotency-key.js';
import type { NewOrder } from '../../src/application/model/new-order.js';
import type { OrderId } from '../../src/domain/order-id.js';
import type { OrderSummary } from '../../src/application/model/order-summary.js';
import type { ProductId } from '../../src/domain/product-id.js';
import { StockSnapshot } from '../../src/domain/stock-snapshot.js';

/** Hand-written fake: the second implementation of the port (PRAC-010), honouring its documented contract. */
export class InMemoryOrderRepository implements OrderRepositoryPort {
  readonly #stock: Map<ProductId, number>;
  readonly #orders: NewOrder[] = [];

  constructor(stock: ReadonlyMap<ProductId, number>) {
    this.#stock = new Map(stock);
  }

  findByIdempotencyKey(customerId: CustomerId, key: IdempotencyKey): Promise<OrderId | undefined> {
    const order = this.#orders.find((each) => each.customerId === customerId && each.idempotencyKey === key);
    return Promise.resolve(order?.id);
  }

  lockStock(): Promise<StockSnapshot> {
    return Promise.resolve(StockSnapshot.openWith(this.#stock));
  }

  insert(order: NewOrder): Promise<void> {
    this.#orders.push(order);
    for (const line of order.lines) {
      this.#stock.set(line.productId, this.stockOf(line.productId) - line.quantity);
    }
    return Promise.resolve();
  }

  find(customerId: CustomerId, orderId: OrderId): Promise<OrderSummary | undefined> {
    const order = this.#orders.find((each) => each.customerId === customerId && each.id === orderId);
    return Promise.resolve(order && { id: order.id, status: 'placed', deliveryDate: order.deliveryDate });
  }

  count(): number {
    return this.#orders.length;
  }

  stockOf(productId: ProductId): number {
    return this.#stock.get(productId) ?? 0;
  }
}

import type { NewOrder } from '../domain/new-order.js';
import { newOrderId } from '../domain/order-id.js';
import type { OrderPolicy } from '../domain/order-policy.js';
import type { OrderSummary } from '../domain/order-summary.js';
import type { StockSnapshot } from '../domain/stock-snapshot.js';
import type { OrderRepositoryPort } from './port/outbound/order-repository-port.js';
import type { TransactionPort } from './port/outbound/transaction-port.js';
import type { OrderQuery, OrderUseCase, PlaceOrderCommand, PlaceOrderResult } from './usecase/order-use-case.js';

/** Orchestrates the ports inside a transaction; the decision itself is the policy's. */
export class OrderService implements OrderUseCase {
  readonly #orders: OrderRepositoryPort;
  readonly #transactions: TransactionPort;
  readonly #policy: OrderPolicy;

  constructor(orders: OrderRepositoryPort, transactions: TransactionPort, policy: OrderPolicy) {
    this.#orders = orders;
    this.#transactions = transactions;
    this.#policy = policy;
  }

  placeOrder(command: PlaceOrderCommand): Promise<PlaceOrderResult> {
    return this.#transactions.inTransaction(async () => {
      // Lock first: two concurrent replays cannot both pass the idempotency check (PRAC-008).
      // The unique constraint (customer_id, idempotency_key) is the backstop.
      const stock = await this.#orders.lockStock(command.lines);
      const existing = await this.#orders.findByIdempotencyKey(command.customerId, command.idempotencyKey);
      return existing === undefined ? this.#place(command, stock) : { kind: 'already_placed', orderId: existing };
    });
  }

  findOrder(query: OrderQuery): Promise<OrderSummary | undefined> {
    return this.#orders.find(query.customerId, query.orderId);
  }

  async #place(command: PlaceOrderCommand, stock: StockSnapshot): Promise<PlaceOrderResult> {
    const decision = this.#policy.evaluate(command.lines, stock);
    switch (decision.kind) {
      case 'rejected':
        return { kind: 'rejected', reason: decision.reason };
      case 'accepted': {
        const order: NewOrder = {
          id: newOrderId(),
          customerId: command.customerId,
          idempotencyKey: command.idempotencyKey,
          lines: command.lines,
          orderDate: decision.orderDate,
          deliveryDate: decision.deliveryDate,
        };
        await this.#orders.insert(order);
        return { kind: 'placed', orderId: order.id };
      }
    }
  }
}

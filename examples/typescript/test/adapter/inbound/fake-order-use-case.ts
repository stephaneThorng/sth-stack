import type {
  OrderQuery,
  OrderUseCase,
  PlaceOrderCommand,
  PlaceOrderResult,
} from '../../../src/application/usecase/order-use-case.js';
import type { OrderSummary } from '../../../src/application/model/order-summary.js';

/** Hand-written fake of the use case for inbound adapter tests: answers what the test set, records what it got. */
export class FakeOrderUseCase implements OrderUseCase {
  nextResult: PlaceOrderResult = { kind: 'rejected', reason: 'shop_closed' };
  lastCommand: PlaceOrderCommand | undefined;
  readonly #orders: { query: OrderQuery; order: OrderSummary }[] = [];

  store(query: OrderQuery, order: OrderSummary): void {
    this.#orders.push({ query, order });
  }

  placeOrder(command: PlaceOrderCommand): Promise<PlaceOrderResult> {
    this.lastCommand = command;
    return Promise.resolve(this.nextResult);
  }

  findOrder(query: OrderQuery): Promise<OrderSummary | undefined> {
    const stored = this.#orders.find(
      (each) => each.query.customerId === query.customerId && each.query.orderId === query.orderId,
    );
    return Promise.resolve(stored?.order);
  }
}

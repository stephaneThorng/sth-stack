import { today, type Clock } from './clock.js';
import type { OrderDecision } from './order-decision.js';
import type { OrderLine } from './order-line.js';
import type { StockSnapshot } from './stock-snapshot.js';

const DELIVERY_DAYS = 2;

/** Decides whether an order can be placed. Pure: everything it needs comes in, today included (ARCH-005). */
export class OrderPolicy {
  readonly #clock: Clock;

  constructor(clock: Clock) {
    this.#clock = clock;
  }

  evaluate(lines: readonly OrderLine[], stock: StockSnapshot): OrderDecision {
    const orderDate = today(this.#clock);
    if (stock.isClosedOn(orderDate)) {
      return { kind: 'rejected', reason: 'shop_closed' };
    }
    const isFullyInStock = lines.every((line) => stock.hasAtLeast(line.productId, line.quantity));
    return isFullyInStock
      ? { kind: 'accepted', orderDate, deliveryDate: orderDate.add({ days: DELIVERY_DAYS }) }
      : { kind: 'rejected', reason: 'out_of_stock' };
  }
}

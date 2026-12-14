import type { ProductId } from './product-id.js';

/** What the policy needs to know about the shop at the time of an order. */
export class StockSnapshot {
  readonly #availableQuantities: ReadonlyMap<ProductId, number>;
  readonly #closedDays: ReadonlySet<string>;

  constructor(availableQuantities: ReadonlyMap<ProductId, number>, closedDays: Iterable<Temporal.PlainDate>) {
    this.#availableQuantities = new Map(availableQuantities);
    this.#closedDays = new Set(Array.from(closedDays, (day) => day.toString()));
  }

  static openWith(availableQuantities: ReadonlyMap<ProductId, number>): StockSnapshot {
    return new StockSnapshot(availableQuantities, []);
  }

  isClosedOn(day: Temporal.PlainDate): boolean {
    return this.#closedDays.has(day.toString());
  }

  hasAtLeast(productId: ProductId, quantity: number): boolean {
    return (this.#availableQuantities.get(productId) ?? 0) >= quantity;
  }
}

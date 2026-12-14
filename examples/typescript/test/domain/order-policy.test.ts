import { describe, expect, it } from 'vitest';
import { fixedClock } from '../../src/domain/clock.js';
import { OrderPolicy } from '../../src/domain/order-policy.js';
import { orderLine } from '../../src/domain/order-line.js';
import { productId } from '../../src/domain/product-id.js';
import { StockSnapshot } from '../../src/domain/stock-snapshot.js';

const MONDAY = Temporal.PlainDate.from('2026-03-02');
const KEYBOARD = productId('keyboard');
const policy = new OrderPolicy(fixedClock(Temporal.Instant.from('2026-03-02T10:00:00Z'), 'Europe/Paris'));

describe('OrderPolicy', () => {
  it('should accept an order when every product is in stock', () => {
    const stock = StockSnapshot.openWith(new Map([[KEYBOARD, 3]]));

    const decision = policy.evaluate([orderLine(KEYBOARD, 3)], stock);

    expect(decision).toEqual({ kind: 'accepted', orderDate: MONDAY, deliveryDate: MONDAY.add({ days: 2 }) });
  });

  it('should reject an order when a product is out of stock', () => {
    const stock = StockSnapshot.openWith(new Map([[KEYBOARD, 0]]));

    const decision = policy.evaluate([orderLine(KEYBOARD, 1)], stock);

    expect(decision).toEqual({ kind: 'rejected', reason: 'out_of_stock' });
  });

  it('should reject an order when the shop is closed today', () => {
    const stock = new StockSnapshot(new Map([[KEYBOARD, 3]]), [MONDAY]);

    const decision = policy.evaluate([orderLine(KEYBOARD, 1)], stock);

    expect(decision).toEqual({ kind: 'rejected', reason: 'shop_closed' });
  });

  it("should take today in the shop's time zone", () => {
    const lateEvening = new OrderPolicy(fixedClock(Temporal.Instant.from('2026-03-01T23:30:00Z'), 'Europe/Paris'));
    const stock = new StockSnapshot(new Map([[KEYBOARD, 3]]), [MONDAY]);

    const decision = lateEvening.evaluate([orderLine(KEYBOARD, 1)], stock);

    expect(decision).toEqual({ kind: 'rejected', reason: 'shop_closed' });
  });
});

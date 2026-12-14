import { describe, expect, it } from 'vitest';
import { OrderService } from '../../src/application/order-service.js';
import {
  placeOrderCommand,
  type PlaceOrderCommand,
  type PlaceOrderResult,
} from '../../src/application/usecase/order-use-case.js';
import { fixedClock } from '../../src/domain/clock.js';
import { parseCustomerId, type CustomerId } from '../../src/domain/customer-id.js';
import { parseIdempotencyKey } from '../../src/domain/idempotency-key.js';
import { orderLine } from '../../src/domain/order-line.js';
import type { OrderId } from '../../src/domain/order-id.js';
import { OrderPolicy } from '../../src/domain/order-policy.js';
import { productId } from '../../src/domain/product-id.js';
import { DirectTransactions } from './direct-transactions.js';
import { InMemoryOrderRepository } from './in-memory-order-repository.js';

const KEYBOARD = productId('keyboard');
const ALICE = parseCustomerId('00000000-0000-0000-0000-00000000000a');
const BOB = parseCustomerId('00000000-0000-0000-0000-00000000000b');

function setUp() {
  const orders = new InMemoryOrderRepository(new Map([[KEYBOARD, 5]]));
  const clock = fixedClock(Temporal.Instant.from('2026-03-02T10:00:00Z'), 'Europe/Paris');
  return { orders, service: new OrderService(orders, new DirectTransactions(), new OrderPolicy(clock)) };
}

function command(customer: CustomerId, key: string, quantity: number): PlaceOrderCommand {
  return placeOrderCommand(customer, parseIdempotencyKey(key), [orderLine(KEYBOARD, quantity)]);
}

function placedId(result: PlaceOrderResult): OrderId {
  if (result.kind !== 'placed') throw new Error(`expected placed, got ${result.kind}`);
  return result.orderId;
}

describe('OrderService', () => {
  it('should place an order and take its quantity out of the stock', async () => {
    const { orders, service } = setUp();

    const result = await service.placeOrder(command(ALICE, 'k-1', 2));

    expect(result.kind).toBe('placed');
    expect(orders.stockOf(KEYBOARD)).toBe(3);
  });

  it('should return the same order when the command is replayed', async () => {
    const { orders, service } = setUp();

    const orderId = placedId(await service.placeOrder(command(ALICE, 'k-1', 1)));
    const replay = await service.placeOrder(command(ALICE, 'k-1', 1));

    expect(replay).toEqual({ kind: 'already_placed', orderId });
    expect(orders.count()).toBe(1);
  });

  it('should place a second order when another customer uses the same key', async () => {
    const { orders, service } = setUp();

    await service.placeOrder(command(ALICE, 'k-1', 1));
    const bob = await service.placeOrder(command(BOB, 'k-1', 1));

    expect(bob.kind).toBe('placed');
    expect(orders.count()).toBe(2);
  });

  it('should reject an order above the stock without storing it', async () => {
    const { orders, service } = setUp();

    const result = await service.placeOrder(command(ALICE, 'k-1', 6));

    expect(result).toEqual({ kind: 'rejected', reason: 'out_of_stock' });
    expect(orders.count()).toBe(0);
  });

  it('should find an order only for the customer who placed it', async () => {
    const { service } = setUp();

    const orderId = placedId(await service.placeOrder(command(ALICE, 'k-1', 1)));

    expect(await service.findOrder({ customerId: ALICE, orderId })).toBeDefined();
    expect(await service.findOrder({ customerId: BOB, orderId })).toBeUndefined();
  });

  it('should refuse a command with two lines for one product', () => {
    const lines = [orderLine(KEYBOARD, 1), orderLine(KEYBOARD, 2)];

    expect(() => placeOrderCommand(ALICE, parseIdempotencyKey('k-1'), lines)).toThrow('one line per product');
  });
});

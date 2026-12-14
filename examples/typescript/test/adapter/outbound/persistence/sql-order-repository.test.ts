import { readFile } from 'node:fs/promises';
import { PostgreSqlContainer, type StartedPostgreSqlContainer } from '@testcontainers/postgresql';
import { sql } from 'kysely';
import { afterAll, beforeAll, beforeEach, describe, expect, it } from 'vitest';
import { createDatabase, type OrderDatabase } from '../../../../src/adapter/outbound/persistence/order-database.js';
import { KyselyTransactionAdapter } from '../../../../src/adapter/outbound/persistence/kysely-transaction-adapter.js';
import { SqlOrderRepository } from '../../../../src/adapter/outbound/persistence/sql-order-repository.js';
import { OrderService } from '../../../../src/application/order-service.js';
import { placeOrderCommand } from '../../../../src/application/usecase/order-use-case.js';
import { fixedClock } from '../../../../src/domain/clock.js';
import { parseCustomerId, type CustomerId } from '../../../../src/domain/customer-id.js';
import { parseIdempotencyKey } from '../../../../src/domain/idempotency-key.js';
import type { NewOrder } from '../../../../src/application/model/new-order.js';
import { newOrderId, type OrderId } from '../../../../src/domain/order-id.js';
import { orderLine } from '../../../../src/domain/order-line.js';
import { OrderPolicy } from '../../../../src/domain/order-policy.js';
import { productId } from '../../../../src/domain/product-id.js';

const MONDAY = Temporal.PlainDate.from('2026-03-02');
const KEYBOARD = productId('keyboard');
const ALICE = parseCustomerId('00000000-0000-0000-0000-00000000000a');
const BOB = parseCustomerId('00000000-0000-0000-0000-00000000000b');

function newOrder(orderId: OrderId, customer: CustomerId, key: string, quantity: number): NewOrder {
  return {
    id: orderId,
    customerId: customer,
    idempotencyKey: parseIdempotencyKey(key),
    lines: [orderLine(KEYBOARD, quantity)],
    orderDate: MONDAY,
    deliveryDate: MONDAY.add({ days: 2 }),
  };
}

/** Against a real PostgreSQL (TEST-002); fails, rather than skips, when Docker is missing (TEST-007). */
describe('SqlOrderRepository', () => {
  let container: StartedPostgreSqlContainer;
  let database: OrderDatabase;
  let transactions: KyselyTransactionAdapter;
  let repository: SqlOrderRepository;

  beforeAll(async () => {
    container = await new PostgreSqlContainer('postgres:17-alpine').start();
    database = createDatabase(container.getConnectionUri());
    const schema = await readFile(new URL('../../../resources/schema.sql', import.meta.url), 'utf8');
    await sql.raw(schema).execute(database);
    transactions = new KyselyTransactionAdapter(database);
    repository = new SqlOrderRepository(transactions);
  });

  afterAll(async () => {
    await database.destroy();
    await container.stop();
  });

  beforeEach(async () => {
    await sql`truncate order_lines, orders, stock, closed_days`.execute(database);
    await database.insertInto('stock').values({ product_id: 'keyboard', quantity: 5 }).execute();
  });

  it('should find a stored order only for its customer', async () => {
    const orderId = newOrderId();
    await repository.insert(newOrder(orderId, ALICE, 'k-1', 2));

    expect(await repository.find(ALICE, orderId)).toEqual({
      id: orderId,
      status: 'placed',
      deliveryDate: MONDAY.add({ days: 2 }),
    });
    expect(await repository.find(BOB, orderId)).toBeUndefined();
  });

  it('should find an idempotency key only for its customer', async () => {
    const orderId = newOrderId();
    await repository.insert(newOrder(orderId, ALICE, 'k-1', 1));

    expect(await repository.findByIdempotencyKey(ALICE, parseIdempotencyKey('k-1'))).toBe(orderId);
    expect(await repository.findByIdempotencyKey(BOB, parseIdempotencyKey('k-1'))).toBeUndefined();
  });

  it('should read the closed days with the locked stock', async () => {
    await database.insertInto('closed_days').values({ day: MONDAY.toString() }).execute();

    const stock = await transactions.inTransaction(() => repository.lockStock([orderLine(KEYBOARD, 1)]));

    expect(stock.isClosedOn(MONDAY)).toBe(true);
    expect(stock.hasAtLeast(KEYBOARD, 5)).toBe(true);
  });

  /** TEST-004: the idempotency check runs after the stock lock, so two simultaneous replays place one order. */
  it('should place one order when the same command arrives twice at once', async () => {
    const clock = fixedClock(Temporal.Instant.from('2026-03-02T10:00:00Z'), 'Europe/Paris');
    const service = new OrderService(repository, transactions, new OrderPolicy(clock));
    const command = placeOrderCommand(ALICE, parseIdempotencyKey('k-1'), [orderLine(KEYBOARD, 1)]);

    const results = await Promise.all([service.placeOrder(command), service.placeOrder(command)]);

    expect(results.map((result) => result.kind).sort()).toEqual(['already_placed', 'placed']);
    expect((await database.selectFrom('orders').select('id').execute()).length).toBe(1);
  });
});

import type { OrderRepositoryPort } from '../../../application/port/outbound/order-repository-port.js';
import type { CustomerId } from '../../../domain/customer-id.js';
import type { IdempotencyKey } from '../../../domain/idempotency-key.js';
import type { NewOrder } from '../../../application/model/new-order.js';
import { parseOrderId, type OrderId } from '../../../domain/order-id.js';
import type { OrderLine } from '../../../domain/order-line.js';
import { parseOrderStatus } from '../../../domain/order-status.js';
import type { OrderSummary } from '../../../application/model/order-summary.js';
import { productId } from '../../../domain/product-id.js';
import { StockSnapshot } from '../../../domain/stock-snapshot.js';
import type { KyselyTransactionAdapter } from './kysely-transaction-adapter.js';

/** Stores and loads; decides nothing. Queries run in the transaction of KyselyTransactionAdapter, if one is open. */
export class SqlOrderRepository implements OrderRepositoryPort {
  readonly #transactions: KyselyTransactionAdapter;

  constructor(transactions: KyselyTransactionAdapter) {
    this.#transactions = transactions;
  }

  async findByIdempotencyKey(customerId: CustomerId, key: IdempotencyKey): Promise<OrderId | undefined> {
    const row = await this.#transactions
      .executor()
      .selectFrom('orders')
      .select('id')
      .where('customer_id', '=', customerId)
      .where('idempotency_key', '=', key) // unique (customer_id, idempotency_key)
      .executeTakeFirst();
    return row && parseOrderId(row.id);
  }

  async lockStock(lines: readonly OrderLine[]): Promise<StockSnapshot> {
    const database = this.#transactions.executor();
    const productIds = lines.map((line) => line.productId);
    const quantities = await database
      .selectFrom('stock')
      .select(['product_id', 'quantity'])
      .where('product_id', 'in', productIds)
      .orderBy('product_id') // every transaction locks in the same order: no deadlock
      .forUpdate()
      .execute();
    const closedDays = await database.selectFrom('closed_days').select('day').execute();
    return new StockSnapshot(
      new Map(quantities.map((row) => [productId(row.product_id), row.quantity])),
      closedDays.map((row) => Temporal.PlainDate.from(row.day)),
    );
  }

  async insert(order: NewOrder): Promise<void> {
    const database = this.#transactions.executor();
    await database
      .insertInto('orders')
      .values({
        id: order.id,
        customer_id: order.customerId,
        idempotency_key: order.idempotencyKey,
        status: 'placed',
        order_date: order.orderDate.toString(),
        delivery_date: order.deliveryDate.toString(),
      })
      .execute();
    for (const line of order.lines) {
      await database
        .insertInto('order_lines')
        .values({ order_id: order.id, product_id: line.productId, quantity: line.quantity })
        .execute();
      await database
        .updateTable('stock')
        .set((column) => ({ quantity: column('quantity', '-', line.quantity) }))
        .where('product_id', '=', line.productId)
        .execute();
    }
  }

  async find(customerId: CustomerId, orderId: OrderId): Promise<OrderSummary | undefined> {
    const row = await this.#transactions
      .executor()
      .selectFrom('orders')
      .select(['status', 'delivery_date'])
      .where('id', '=', orderId)
      .where('customer_id', '=', customerId)
      .executeTakeFirst();
    return (
      row && {
        id: orderId,
        status: parseOrderStatus(row.status),
        deliveryDate: Temporal.PlainDate.from(row.delivery_date),
      }
    );
  }
}

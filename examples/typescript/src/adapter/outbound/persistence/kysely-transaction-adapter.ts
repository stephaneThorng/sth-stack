import { AsyncLocalStorage } from 'node:async_hooks';
import type { Kysely, Transaction } from 'kysely';
import type { TransactionPort } from '../../../application/port/outbound/transaction-port.js';
import type { OrderDatabase, OrderTables } from './order-database.js';

/** Repositories that ask executor() join the transaction opened here, on the asynchronous chain that awaits it. */
export class KyselyTransactionAdapter implements TransactionPort {
  readonly #database: OrderDatabase;
  readonly #current = new AsyncLocalStorage<Transaction<OrderTables>>();

  constructor(database: OrderDatabase) {
    this.#database = database;
  }

  inTransaction<T>(work: () => Promise<T>): Promise<T> {
    return this.#database.transaction().execute((transaction) => this.#current.run(transaction, work));
  }

  executor(): Kysely<OrderTables> {
    return this.#current.getStore() ?? this.#database;
  }
}

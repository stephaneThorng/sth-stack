import type { TransactionPort } from '../../src/application/port/outbound/transaction-port.js';

/** Hand-written fake: runs the work directly, as a test with one caller needs no isolation. */
export class DirectTransactions implements TransactionPort {
  inTransaction<T>(work: () => Promise<T>): Promise<T> {
    return work();
  }
}

export interface TransactionPort {
  /** Runs the work in one transaction: every repository call it awaits commits or rolls back together. */
  inTransaction<T>(work: () => Promise<T>): Promise<T>;
}
